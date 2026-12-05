package aktual.budget.list.vm

import aktual.api.client.SyncApiImpl
import aktual.api.model.sync.UserFile
import aktual.budget.model.Budget
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.utils.BudgetFiles
import aktual.core.model.KeyId
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.di.BudgetGraph
import aktual.prefs.KeyPreferences
import aktual.test.SyncResponses
import aktual.test.TemporaryFolder
import aktual.test.emptyMockEngine
import aktual.test.respondJson
import aktual.test.testBudgetFiles
import aktual.test.testHttpClient
import alakazam.test.TestCoroutineContexts
import alakazam.test.standardDispatcher
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode.Companion.BadRequest
import io.ktor.http.HttpStatusCode.Companion.Forbidden
import io.ktor.http.HttpStatusCode.Companion.InternalServerError
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class BudgetReconcilerTest {
  @InterceptTest val temporaryFolder = TemporaryFolder()

  private lateinit var reconciler: BudgetReconciler
  private lateinit var files: BudgetFiles
  private lateinit var keyPreferences: KeyPreferences
  private var openBudget: BudgetGraph? = null
  private val mockEngine: MockEngine.Queue = emptyMockEngine()

  @AfterTest
  fun after() {
    mockEngine.close()
  }

  private fun runReconcilerTest(hasKeys: Boolean = false, action: suspend TestScope.() -> Unit) =
    runTest {
      files = testBudgetFiles(temporaryFolder)
      val contexts = TestCoroutineContexts(standardDispatcher)
      keyPreferences = mockk { coEvery { contains(any()) } returns hasKeys }
      reconciler =
        BudgetReconciler(
          server = SERVER_URL,
          files = files,
          keyPreferences = keyPreferences,
          contexts = contexts,
          accessChecker =
            BudgetAccessChecker(
              token = TOKEN,
              syncApi = SyncApiImpl(testHttpClient(mockEngine), SYSTEM, SERVER_URL),
              contexts = contexts,
            ),
          runLevelState = mockk { every { get(BudgetGraph::class) } answers { openBudget } },
        )
      action()
    }

  @Test
  fun `Server file with matching local groupId is Synced`() = runReconcilerTest {
    seedLocal(BudgetId("a"), groupId = "g1", name = "Main")

    val result =
      reconciler.reconcile(remote = listOf(userFile(id = "a", groupId = "g1", name = "Main")))

    assertThat(result)
      .containsExactly(
        Budget.Synced(
          name = "Main",
          hasKey = false,
          encryptKeyId = null,
          cloudFileId = BudgetId("a"),
          groupId = "g1",
          owner = null,
          localId = BudgetId("a"),
        ),
      )
  }

  @Test
  fun `Server file with mismatched local groupId is Detached`() = runReconcilerTest {
    seedLocal(BudgetId("a"), groupId = "g1", name = "Main")

    val result =
      reconciler.reconcile(remote = listOf(userFile(id = "a", groupId = "g2", name = "Main")))

    assertThat(result)
      .containsExactly(
        Budget.Detached(
          name = "Main",
          hasKey = false,
          encryptKeyId = null,
          cloudFileId = BudgetId("a"),
          groupId = "g2",
          owner = null,
          localId = BudgetId("a"),
        ),
      )
  }

  @Test
  fun `Server file with no local copy is Remote`() = runReconcilerTest {
    val result =
      reconciler.reconcile(remote = listOf(userFile(id = "a", groupId = "g1", name = "Main")))

    assertThat(result)
      .containsExactly(
        Budget.Remote(
          name = "Main",
          hasKey = false,
          encryptKeyId = null,
          cloudFileId = BudgetId("a"),
          groupId = "g1",
          owner = null,
        ),
      )
  }

  @Test
  fun `Local with cloud metadata but missing from server is Broken`() = runReconcilerTest {
    seedLocal(BudgetId("a"), groupId = "g1", name = "Orphan")
    mockEngine += { respondJson(SyncResponses.GET_USER_FILE_INFO_NO_FILE_400, BadRequest) }

    val result = reconciler.reconcile(remote = emptyList())

    assertThat(result)
      .containsExactly(
        Budget.Broken(
          name = "Orphan",
          hasKey = false,
          encryptKeyId = null,
          cloudFileId = BudgetId("a"),
          groupId = "g1",
          localId = BudgetId("a"),
        ),
      )
  }

  @Test
  fun `Local the server refuses access to is hidden`() = runReconcilerTest {
    seedLocal(BudgetId("a"), groupId = "g1", name = "Someone else's")
    mockEngine += { respond("file-access-not-allowed", Forbidden) }

    val result = reconciler.reconcile(remote = emptyList())

    assertThat(result).isEmpty()
  }

  @Test
  fun `Local stays Broken when the access check fails`() = runReconcilerTest {
    seedLocal(BudgetId("a"), groupId = "g1", name = "Orphan")
    mockEngine += { respond("oops", InternalServerError) }

    val result = reconciler.reconcile(remote = emptyList())

    assertThat(result)
      .containsExactly(
        Budget.Broken(
          name = "Orphan",
          hasKey = false,
          encryptKeyId = null,
          cloudFileId = BudgetId("a"),
          groupId = "g1",
          localId = BudgetId("a"),
        ),
      )
  }

  @Test
  fun `Access is checked once per server file list`() = runReconcilerTest {
    seedLocal(BudgetId("a"), groupId = "g1", name = "Someone else's")
    mockEngine += { respond("file-access-not-allowed", Forbidden) }
    mockEngine += { respond("file-access-not-allowed", Forbidden) }
    val remote = emptyList<UserFile>()

    reconciler.reconcile(remote)
    reconciler.reconcile(remote)
    assertThat(mockEngine.requestHistory.size).isEqualTo(1)

    reconciler.reconcile(remote = mutableListOf())
    assertThat(mockEngine.requestHistory.size).isEqualTo(2)
  }

  @Test
  fun `Shared budget moves into the server's folder once the server lists it`() =
    runReconcilerTest {
      seedLocal(BudgetId("a"), groupId = "g1", name = "Main")

      reconciler.reconcile(remote = listOf(userFile(id = "a", groupId = "g1", name = "Main")))

      assertThat(files.listAllDirectories())
        .containsExactly(files.serverDirectory(SERVER_URL) / "a")
    }

  @Test
  fun `Open shared budget isn't moved`() = runReconcilerTest {
    seedLocal(BudgetId("a"), groupId = "g1", name = "Main")
    openBudget = mockk { every { id } returns BudgetId("a") }

    reconciler.reconcile(remote = listOf(userFile(id = "a", groupId = "g1", name = "Main")))

    assertThat(files.listAllDirectories()).containsExactly(files.directoryPath / "a")
  }

  @Test
  fun `Shared budget the server doesn't list stays shared`() = runReconcilerTest {
    seedLocal(BudgetId("a"), groupId = "g1", name = "Orphan")
    mockEngine += { respondJson(SyncResponses.GET_USER_FILE_INFO_NO_FILE_400, BadRequest) }

    reconciler.reconcile(remote = emptyList())

    assertThat(files.listAllDirectories()).containsExactly(files.directoryPath / "a")
  }

  @Test
  fun `Another server's budgets are hidden`() = runReconcilerTest {
    seedLocal(BudgetId("a"), groupId = "g1", name = "Elsewhere", server = OTHER_SERVER_URL)

    val result = reconciler.reconcile(remote = emptyList())

    assertThat(result).isEmpty()
    assertThat(mockEngine.requestHistory).isEmpty()
  }

  @Test
  fun `This server's budget missing from its list is Broken`() = runReconcilerTest {
    seedLocal(BudgetId("a"), groupId = "g1", name = "Orphan", server = SERVER_URL)
    mockEngine += { respondJson(SyncResponses.GET_USER_FILE_INFO_NO_FILE_400, BadRequest) }

    val result = reconciler.reconcile(remote = emptyList())

    assertThat(result)
      .containsExactly(
        Budget.Broken(
          name = "Orphan",
          hasKey = false,
          encryptKeyId = null,
          cloudFileId = BudgetId("a"),
          groupId = "g1",
          localId = BudgetId("a"),
        ),
      )
  }

  @Test
  fun `Local without cloud metadata is Local`() = runReconcilerTest {
    files.directory(BudgetId("a"), server = null, mkdirs = true)

    val result = reconciler.reconcile(remote = emptyList())

    assertThat(result)
      .containsExactly(
        Budget.Local(id = BudgetId("a"), name = "a", hasKey = false, encryptKeyId = null),
      )
  }

  @Test
  fun `Offline surfaces local cloud-tagged budgets as Unknown`() = runReconcilerTest {
    seedLocal(BudgetId("a"), groupId = "g1", name = "Main")

    val result = reconciler.reconcile(remote = null)

    assertThat(result)
      .containsExactly(
        Budget.Unknown(
          name = "Main",
          hasKey = false,
          encryptKeyId = null,
          cloudFileId = BudgetId("a"),
          groupId = "g1",
          localId = BudgetId("a"),
        ),
      )
  }

  @Test
  fun `Local dir matching server file id without metadata is not duplicated`() = runReconcilerTest {

    // Mimic a freshly downloaded budget: directory named after the cloud file id, but metadata.json
    // not written yet. This must collapse to a single entry rather than emitting both a Remote and
    // a Local sharing the same directoryId
    files.directory(BudgetId("a"), server = null, mkdirs = true)

    val result =
      reconciler.reconcile(remote = listOf(userFile(id = "a", groupId = "g1", name = "Main")))

    val expected =
      Budget.Detached(
        name = "Main",
        hasKey = false,
        encryptKeyId = null,
        cloudFileId = BudgetId("a"),
        groupId = "g1",
        owner = null,
        localId = BudgetId("a"),
      )
    assertThat(result).containsExactly(expected)
  }

  @Test
  fun `Local copy keeps its own directory when created on this device`() = runReconcilerTest {
    seedLocal(BudgetId("My-Budget-0123456"), groupId = "g1", name = "Main", cloudFileId = "a")

    val result =
      reconciler.reconcile(remote = listOf(userFile(id = "a", groupId = "g1", name = "Main")))

    assertThat(result)
      .containsExactly(
        Budget.Synced(
          name = "Main",
          hasKey = false,
          encryptKeyId = null,
          cloudFileId = BudgetId("a"),
          groupId = "g1",
          owner = null,
          localId = BudgetId("My-Budget-0123456"),
        ),
      )
  }

  @Test
  fun `Server file marked deleted is filtered out`() = runReconcilerTest {
    val result =
      reconciler.reconcile(
        remote = listOf(userFile(id = "a", groupId = "g1", name = "Gone").copy(deleted = 1)),
      )

    assertThat(result).isEmpty()
  }

  @Test
  fun `Encrypted file with stored key has hasKey=true`() =
    runReconcilerTest(hasKeys = true) {
      val result =
        reconciler.reconcile(
          remote =
            listOf(
              userFile(id = "a", groupId = "g1", name = "Main", encryptKeyId = KeyId("key-1")),
            ),
        )

      assertThat(result)
        .containsExactly(
          Budget.Remote(
            name = "Main",
            hasKey = true,
            encryptKeyId = "key-1",
            cloudFileId = BudgetId("a"),
            groupId = "g1",
            owner = null,
          ),
        )
    }

  private fun seedLocal(
    id: BudgetId,
    groupId: String,
    name: String,
    cloudFileId: String = id.value,
    server: ServerUrl? = null,
  ) {
    if (server != null) files.createInServer(id, server)
    val metadata =
      DbMetadata(cloudFileId = BudgetId(cloudFileId), groupId = groupId, budgetName = name)
    files.writeMetadata(id, server, metadata)
  }

  private fun userFile(id: String, groupId: String, name: String, encryptKeyId: KeyId? = null) =
    UserFile(
      deleted = 0,
      fileId = BudgetId(id),
      groupId = groupId,
      name = name,
      encryptKeyId = encryptKeyId,
      owner = null,
    )

  private companion object {
    val TOKEN = Token(value = "abc-123")
    val SERVER_URL = ServerUrl(Https, "test.unused.com")
    val OTHER_SERVER_URL = ServerUrl(Http, "localhost:5006")
  }
}

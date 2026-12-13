package aktual.about.ui.licenses

import aktual.about.model.ArtifactDetail
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronRight
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.lineHeights
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.CardRow
import aktual.core.ui.ColorParameters
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.HorizontalSpacer
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import aktual.core.ui.card
import aktual.core.ui.padding
import aktual.core.ui.rememberHighlighted
import aktual.theme.Colors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.text.ParagraphIntrinsics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.persistentListOf

/** Keep in sync with [ShimmerArtifactItem] */
@Composable
internal fun ArtifactItem(
  artifact: ArtifactDetail,
  onLaunchUrl: (url: String) -> Unit,
  modifier: Modifier = Modifier,
  query: String = "",
) {
  val url = artifact.scm?.url
  CardRow(
    modifier = modifier.padding(horizontal = Dimens.Large, vertical = Dimens.Small),
    contentPadding = Dimens.Large.padding,
    onClick = url?.let { { onLaunchUrl(it) } },
    onClickLabel = Strings.licensesItemLaunch,
    verticalAlignment = CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Top) {
      Text(
        text = artifact.name ?: artifact.artifactId,
        fontWeight = TitleWeight,
        color = colors.accentText,
        fontSize = TitleSize,
      )

      val headerStyle = LocalTextStyle.current.copy(fontSize = TextSize)

      val headerWidth =
        persistentListOf(
            Strings.licensesItemArtifact,
            Strings.licensesItemVersion,
            Strings.licensesItemLicense,
          )
          .maxOf { estimateTextWidth(it) }

      LibraryTableRow(
        title = Strings.licensesItemArtifact,
        value = artifact.fullArtifact,
        headerStyle = headerStyle,
        headerWidth = headerWidth,
        query = query,
      )
      LibraryTableRow(
        title = Strings.licensesItemVersion,
        value = artifact.version,
        headerStyle = headerStyle,
        headerWidth = headerWidth,
        query = query,
      )
      LibraryTableRow(
        title = Strings.licensesItemLicense,
        value = artifact.license(),
        headerStyle = headerStyle,
        headerWidth = headerWidth,
        query = query,
      )
    }

    if (url != null) {
      Icon(
        modifier = Modifier.padding(start = Dimens.Large).size(ChevronSize),
        imageVector = AktualIcons.CheveronRight,
        contentDescription = null,
        tint = colors.textTertiary,
      )
    }
  }
}

/** Keep in sync with [ArtifactItem] */
@Composable
internal fun ShimmerArtifactItem(shimmer: Shimmer, modifier: Modifier = Modifier) {
  val titleStyle = LocalTextStyle.current.copy(fontWeight = TitleWeight, fontSize = TitleSize)
  val rowStyle = LocalTextStyle.current.copy(fontSize = TextSize, lineHeight = LineHeight)

  Row(
    modifier =
      modifier
        .padding(horizontal = Dimens.Large, vertical = Dimens.Small)
        .card(colors)
        .padding(Dimens.Large)
        .shimmer(shimmer),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Dimens.Large),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      ShimmerLine(titleStyle, Modifier.fillMaxWidth(fraction = 0.5f))
      repeat(times = 3) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Large)) {
          ShimmerLine(rowStyle, Modifier.width(ShimmerHeaderWidth))
          ShimmerLine(rowStyle, Modifier.weight(1f))
        }
      }
    }

    ShimmerBlock(Modifier.size(ChevronSize))
  }
}

@Stable
@Composable
private fun estimateTextWidth(
  text: String,
  density: Density = LocalDensity.current,
  resolver: FontFamily.Resolver = LocalFontFamilyResolver.current,
  style: TextStyle = LocalTextStyle.current,
  localeList: LocaleList = LocalLocaleList.current,
): Dp {
  val textStyle = remember(style) { style.copy(fontSize = TextSize) }
  val widthInPx =
    remember(text, textStyle, density, resolver, localeList) {
      ParagraphIntrinsics(
          text = text,
          style = textStyle,
          annotations = emptyList(),
          density = density,
          fontFamilyResolver = resolver,
          placeholders = emptyList(),
          softWrap = true,
          defaultLocaleList = localeList,
        )
        .maxIntrinsicWidth
    }

  return with(density) { widthInPx.toDp() }
}

@get:Stable
private val ArtifactDetail.fullArtifact
  get() = "$groupId:$artifactId"

@Composable
private fun ArtifactDetail.license(): String {
  val known = spdxLicenses.firstOrNull()
  if (known != null) return known.name
  val unknown = unknownLicenses.firstOrNull()
  if (unknown != null) return unknown.name ?: Strings.commonUnknown
  error("No licenses for $this?")
}

@Composable
private fun LibraryTableRow(
  title: String,
  value: String?,
  headerStyle: TextStyle,
  headerWidth: Dp,
  query: String,
  modifier: Modifier = Modifier,
) {
  if (value.isNullOrEmpty()) {
    return
  }

  Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
    Text(
      modifier = Modifier.width(headerWidth),
      text = title,
      textAlign = Start,
      color = colors.textSecondary,
      lineHeight = LineHeight,
      style = headerStyle,
    )

    HorizontalSpacer(Dimens.Large)

    Text(
      modifier = Modifier.weight(1f),
      text = rememberHighlighted(value, query),
      textAlign = Start,
      lineHeight = LineHeight,
      fontSize = TextSize,
    )
  }
}

private val LineHeight = lineHeights.mediumPlus
private val TextSize = textSizes.small
private val TitleSize = textSizes.mediumPlus
private val TitleWeight = FontWeight.SemiBold

private val ShimmerHeaderWidth = 48.dp
private val ChevronSize = 16.dp

@Preview
@Composable
private fun PreviewArtifactItem(
  @PreviewParameter(ArtifactItemProvider::class) params: ColorParams<ArtifactDetail>,
) = PreviewWithColorParams(params) { ArtifactItem(artifact = this, onLaunchUrl = {}) }

private class ArtifactItemProvider :
  ColorParamsProvider<ArtifactDetail>(
    MoleculeRuntime,
    ComposeMaterialRipple,
    FragmentKtx,
    Slf4jApi,
  )

@Preview
@Composable
private fun PreviewShimmerArtifactItem(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { ShimmerArtifactItem(rememberShimmer(Window)) }

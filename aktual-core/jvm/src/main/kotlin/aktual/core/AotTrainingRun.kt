package aktual.core

// Set by the Compose plugin while it launches the packaged app to build the AOT cache
fun isAotTrainingRun(): Boolean = System.getProperty("compose.aot.training-run") == "true"

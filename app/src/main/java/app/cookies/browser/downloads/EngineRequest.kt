package app.cookies.browser.downloads

/** What the engine is asked to do with one address, as the words of a command line. */
internal class EngineRequest(private val url: String) {
    private val words = ArrayList<String>()

    fun addOption(name: String) { words += name }
    fun addOption(name: String, value: Any) { words += name; words += value.toString() }

    fun buildCommand(): List<String> = words + url
}

/** The engine ended with an error. The message is what it wrote. */
internal class EngineFailure(message: String) : Exception(message)

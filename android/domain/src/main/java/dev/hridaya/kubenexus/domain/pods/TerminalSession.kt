package dev.hridaya.kubenexus.domain.pods

interface TerminalSession {
    fun write(input: String)
    fun writeBytes(bytes: ByteArray)

    /**
     * Tells the remote TTY its window size in character cells. Sessions without a TTY
     * ignore it.
     */
    fun resize(columns: Int, rows: Int) = Unit

    fun close()
}

/** Receives the events of a [TerminalSession], from a native thread. [onDone] is always last. */
interface TerminalListener {
    /** Raw terminal output, which may end in the middle of a character. */
    fun onOutput(bytes: ByteArray)

    /** The container cannot run the command, for example because its image has no such shell. */
    fun onCommandNotFound()

    fun onError(message: String)

    fun onDone()
}

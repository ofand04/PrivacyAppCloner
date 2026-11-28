package com.ofand04.virtualandroid.runtime

import java.io.File
import java.io.IOException

object SessionFiles {
    const val RECORD = "session.rec"
    const val STOP_REQUEST = "stop.req"

    fun write(dir: File, record: SessionRecord) {
        val tmp = File(dir, "$RECORD.tmp")
        tmp.writeText(record.encode())
        if (!tmp.renameTo(File(dir, RECORD))) tmp.delete()
    }

    fun read(dir: File): SessionRecord? = try {
        val file = File(dir, RECORD)
        if (file.isFile && file.length() < 512) SessionRecord.parse(file.readText()) else null
    } catch (e: IOException) {
        null
    }

    fun requestStop(dir: File) {
        dir.mkdirs()
        File(dir, STOP_REQUEST).writeText("1")
    }

    fun stopRequested(dir: File): Boolean = File(dir, STOP_REQUEST).exists()

    fun clearStopRequest(dir: File) {
        File(dir, STOP_REQUEST).delete()
    }
}

package dev.tvhome.remote.data

import java.io.File

class DeviceStore(private val file: File) {
    @Synchronized
    fun load(): List<SavedDevice> {
        if (!file.exists()) return emptyList()
        val text = file.readText()
        if (text.isBlank()) return emptyList()
        return text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { decode(it) }
            .toList()
    }

    @Synchronized
    fun save(devices: List<SavedDevice>) {
        file.parentFile?.mkdirs()
        val body = buildString {
            appendLine("# VioTV saved devices v1")
            devices.forEach { appendLine(encode(it)) }
        }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(body)
        if (!tmp.renameTo(file)) {
            file.writeText(body)
            tmp.delete()
        }
    }

    @Synchronized
    fun upsert(device: SavedDevice): List<SavedDevice> {
        val current = load().toMutableList()
        val index = current.indexOfFirst { it.id == device.id || hostsMatch(it, device) }
        if (index >= 0) current[index] = device.copy(id = current[index].id) else current += device
        save(current)
        return current
    }

    @Synchronized
    fun remove(id: String): List<SavedDevice> {
        val next = load().filterNot { it.id == id }
        save(next)
        return next
    }

    @Synchronized
    fun findByHost(host: String): SavedDevice? = load().firstOrNull { it.host == host }

    @Synchronized
    fun markPaired(id: String, fingerprint: String?): SavedDevice? {
        val current = load()
        val device = current.firstOrNull { it.id == id } ?: return null
        val updated = device.copy(paired = true, serverCertSha256 = fingerprint ?: device.serverCertSha256)
        upsert(updated)
        return updated
    }

    private fun hostsMatch(a: SavedDevice, b: SavedDevice): Boolean =
        a.host == b.host && a.remotePort == b.remotePort

    companion object {
        fun encode(device: SavedDevice): String = listOf(
            escape(device.id),
            escape(device.name),
            escape(device.host),
            device.remotePort.toString(),
            device.pairingPort.toString(),
            if (device.paired) "1" else "0",
            escape(device.serverCertSha256.orEmpty()),
            device.lastConnectedAt.toString(),
            escape(device.manufacturer),
            escape(device.model),
        ).joinToString("|")

        fun decode(line: String): SavedDevice? {
            val parts = splitEscaped(line)
            if (parts.size < 6) return null
            return SavedDevice(
                id = parts[0],
                name = parts[1],
                host = parts[2],
                remotePort = parts[3].toIntOrNull() ?: 6466,
                pairingPort = parts[4].toIntOrNull() ?: 6467,
                paired = parts[5] == "1",
                serverCertSha256 = parts.getOrNull(6)?.ifBlank { null },
                lastConnectedAt = parts.getOrNull(7)?.toLongOrNull() ?: 0L,
                manufacturer = parts.getOrNull(8).orEmpty(),
                model = parts.getOrNull(9).orEmpty(),
            )
        }

        private fun escape(value: String): String =
            value.replace("\\", "\\\\").replace("|", "\\|").replace("\n", "\\n")

        private fun splitEscaped(line: String): List<String> {
            val parts = mutableListOf<String>()
            val current = StringBuilder()
            var escaped = false
            for (ch in line) {
                when {
                    escaped -> {
                        current.append(
                            when (ch) {
                                'n' -> '\n'
                                else -> ch
                            },
                        )
                        escaped = false
                    }
                    ch == '\\' -> escaped = true
                    ch == '|' -> {
                        parts += current.toString()
                        current.clear()
                    }
                    else -> current.append(ch)
                }
            }
            parts += current.toString()
            return parts
        }
    }
}

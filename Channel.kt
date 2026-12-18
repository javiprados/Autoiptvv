package com.example.autoiptv

data class Channel(val name: String, val url: String, val group: String, val logo: String?)

object M3uParser {
    private val attr = Regex("""([\w-]+)="([^"]*)"""")

    fun parse(text: String): List<Channel> {
        val out = ArrayList<Channel>()
        var name: String? = null
        var group = "Sin grupo"
        var logo: String? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF") -> {
                    val a = attr.findAll(line).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    group = a["group-title"]?.takeIf { it.isNotBlank() } ?: "Sin grupo"
                    logo = a["tvg-logo"]
                    name = line.substringAfterLast(',').trim().ifEmpty { a["tvg-name"] ?: "Canal" }
                }
                line.startsWith("#EXTGRP:") -> group = line.removePrefix("#EXTGRP:").trim().ifEmpty { "Sin grupo" }
                line.isEmpty() || line.startsWith("#") -> {}
                else -> {
                    out += Channel(name ?: line.substringAfterLast('/'), line, group, logo)
                    name = null; group = "Sin grupo"; logo = null
                }
            }
        }
        return out
    }
}

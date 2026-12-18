// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store

import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** Default resources for the plain JVM suite. Keep its English expectations independent of the host locale. */
internal class EnglishStrings : StringSource {
    private val strings = mutableMapOf<Int, String>()
    private val plurals = mutableMapOf<Int, Map<String, String>>()

    init {
        val file = File("src/main/res/values/strings.xml")
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        fun Element.children(tag: String): List<Element> {
            val nodes = getElementsByTagName(tag)
            return List(nodes.length) { nodes.item(it) as Element }
        }
        fun Element.value() = textContent.replace("\\'", "'").replace("\\\"", "\"").replace("\\u0020", " ")
        for (item in root.children("string")) {
            val id = R.string::class.java.getField(item.getAttribute("name")).getInt(null)
            strings[id] = item.value()
        }
        for (group in root.children("plurals")) {
            val id = R.plurals::class.java.getField(group.getAttribute("name")).getInt(null)
            plurals[id] = group.children("item").associate { it.getAttribute("quantity") to it.value() }
        }
    }

    override fun string(id: Int, vararg args: Any?) = strings.getValue(id).format(Locale.ENGLISH, *args)

    override fun quantity(id: Int, count: Int, vararg args: Any?) =
        plurals.getValue(id).getValue(if (count == 1) "one" else "other").format(Locale.ENGLISH, *args)
}

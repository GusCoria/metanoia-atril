package io.github.guscoria.metanoiaatril.data.book

import android.graphics.Bitmap
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Un EPUB 3 mínimo y válido; [text] cambia su huella. */
internal fun File.writeEpub(title: String, author: String, text: String, cover: Boolean = false) {
    ZipOutputStream(outputStream()).use { zip ->
        fun entry(path: String, content: String, stored: Boolean = false) {
            val bytes = content.toByteArray()
            val entry = ZipEntry(path)
            if (stored) {
                // El primer archivo, sin comprimir, como pide el formato.
                entry.method = ZipEntry.STORED
                entry.size = bytes.size.toLong()
                entry.compressedSize = entry.size
                entry.crc = CRC32().apply { update(bytes) }.value
            }
            zip.putNextEntry(entry)
            zip.write(bytes)
            zip.closeEntry()
        }
        fun page(body: String) = """<?xml version="1.0" encoding="UTF-8"?>
            <html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops" lang="es">
            <head><title>$title</title></head><body>$body</body></html>"""
        entry("mimetype", "application/epub+zip", stored = true)
        entry(
            "META-INF/container.xml",
            """<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
            <rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""",
        )
        entry(
            "OEBPS/content.opf",
            """<?xml version="1.0" encoding="UTF-8"?>
            <package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id" xml:lang="es">
            <metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">urn:uuid:$name</dc:identifier>
            <dc:title>$title</dc:title><dc:creator>$author</dc:creator><dc:language>es</dc:language>
            <meta property="dcterms:modified">2026-12-21T00:00:00Z</meta></metadata>
            <manifest>${if (cover) "<item id=\"cover\" href=\"cover.png\" media-type=\"image/png\" properties=\"cover-image\"/>" else ""}<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
            <item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/></manifest>
            <spine><itemref idref="c1"/></spine></package>""",
        )
        entry("OEBPS/nav.xhtml", page("""<nav epub:type="toc"><ol><li><a href="c1.xhtml">Uno</a></li></ol></nav>"""))
        entry("OEBPS/c1.xhtml", page("<h1>$title</h1><p>$text</p>"))
        if (cover) {
            zip.putNextEntry(ZipEntry("OEBPS/cover.png"))
            Bitmap.createBitmap(60, 90, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, zip)
            zip.closeEntry()
        }
    }
}

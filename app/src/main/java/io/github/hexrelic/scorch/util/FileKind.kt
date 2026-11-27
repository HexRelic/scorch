package io.github.hexrelic.scorch.util

/**
 * What kind of file a name looks like, for the icon and the preview. Decided from the
 * extension only: it is cheap, it never opens the file, and a wrong guess costs nothing more
 * than the wrong icon. Previews check the bytes themselves before trusting it.
 */
enum class FileKind {
    IMAGE, VIDEO, AUDIO, PDF, DOCUMENT, SPREADSHEET, PRESENTATION, TEXT, CODE, DATA,
    ARCHIVE, APK, EBOOK, DATABASE, KEY, DISK_IMAGE, FONT, OTHER;

    companion object {
        private val byExtension: Map<String, FileKind> = buildMap {
            fun put(kind: FileKind, vararg extensions: String) = extensions.forEach { put(it, kind) }
            put(IMAGE, "jpg", "jpeg", "jfif", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "svg", "tif", "tiff", "dng", "raw", "ico")
            put(VIDEO, "mp4", "m4v", "mkv", "webm", "mov", "avi", "3gp", "3g2", "ts", "wmv", "flv")
            put(AUDIO, "mp3", "m4a", "aac", "ogg", "oga", "opus", "flac", "wav", "amr", "wma", "mid", "midi")
            put(PDF, "pdf")
            put(DOCUMENT, "doc", "docx", "odt", "rtf", "pages", "wpd")
            put(SPREADSHEET, "xls", "xlsx", "ods", "csv", "tsv", "numbers")
            put(PRESENTATION, "ppt", "pptx", "odp", "key")
            put(TEXT, "txt", "md", "markdown", "log", "nfo", "rst", "tex", "srt", "vtt")
            put(
                CODE, "kt", "kts", "java", "py", "js", "mjs", "ts", "tsx", "jsx", "c", "h", "cpp",
                "hpp", "cs", "go", "rs", "swift", "rb", "php", "sh", "bash", "zsh", "bat", "ps1",
                "html", "htm", "css", "scss", "sql", "lua", "dart", "gradle",
            )
            put(DATA, "json", "xml", "yaml", "yml", "toml", "ini", "cfg", "conf", "properties", "plist", "env", "ics", "vcf")
            put(ARCHIVE, "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst", "lz4", "cab")
            put(APK, "apk", "apks", "xapk", "apkm", "aab")
            put(EBOOK, "epub", "mobi", "azw", "azw3", "fb2", "djvu", "cbz", "cbr")
            put(DATABASE, "db", "sqlite", "sqlite3", "realm", "mdb", "accdb")
            put(KEY, "pem", "crt", "cer", "der", "p12", "pfx", "jks", "keystore", "kdbx", "gpg", "pgp", "asc", "ovpn", "pub")
            put(DISK_IMAGE, "iso", "img", "dmg", "vhd", "vhdx", "vmdk", "qcow2", "bin")
            put(FONT, "ttf", "otf", "woff", "woff2")
        }

        /** "ts" is both TypeScript and an MPEG transport stream; on a phone the video wins. */
        private val overrides = mapOf("ts" to VIDEO, "key" to PRESENTATION)

        fun extension(name: String): String {
            val dot = name.lastIndexOf('.')
            // ".bashrc" is a hidden file with no extension, not a file of type "bashrc".
            if (dot <= 0 || dot == name.length - 1) return ""
            return name.substring(dot + 1).lowercase()
        }

        fun of(name: String): FileKind {
            val ext = extension(name)
            if (ext.isEmpty()) return OTHER
            return overrides[ext] ?: byExtension[ext] ?: OTHER
        }

        /** Short label drawn on the icon: the real extension, at most four characters. */
        fun badgeLabel(name: String): String? {
            val ext = extension(name)
            if (ext.isEmpty() || ext.length > 4 || !ext.all { it.isLetterOrDigit() }) return null
            return ext.uppercase()
        }
    }
}

object KotlinProbe {
    private fun allowed(c: Int): Boolean = c in 65..90 || c in 97..122 || c in 48..57 || c == 95 || c == 45
    @JvmStatic fun valid(s: String?): Boolean {
        if (s == null || s.length != 11) return false
        for (i in 0 until 11) if (!allowed(s[i].code)) return false
        return true
    }
    @JvmStatic fun batch(b: ByteArray): Int {
        var count = 0
        var i = 0
        while (i < b.size) {
            var ok = true
            for (j in 0 until 11) if (!allowed(b[i+j].toInt() and 255)) { ok = false; break }
            if (ok) count++
            i += 11
        }
        return count
    }
}

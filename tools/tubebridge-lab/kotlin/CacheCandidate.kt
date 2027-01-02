object CacheCandidate {
    @JvmStatic fun diskBytes(free: Long, constrained: Boolean): Long {
        val m = 1048576L
        return when {
            free < 256*m -> 8*m
            free >= 8192*m -> (if (constrained) 96 else 128)*m
            free >= 4096*m -> 64*m
            constrained -> if (free >= 2048*m) 32*m else 16*m
            else -> if (free >= 1024*m) 32*m else 16*m
        }
    }
}

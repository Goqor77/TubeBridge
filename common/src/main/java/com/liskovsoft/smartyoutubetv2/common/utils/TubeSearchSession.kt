package com.liskovsoft.smartyoutubetv2.common.utils

import java.lang.ref.WeakReference

/** Presenter-owned search state. Same serialized presenter/Rx callback contract as before. */
class TubeSearchSession {
    private var generation = 0L
    private var activeView = WeakReference<Any>(null)
    private var activeQuery: String? = null
    private var activeFilters = 0
    private var activeChildMode = false
    private var activeAccount: Any? = null

    fun matches(view: Any?, query: String?, filters: Int, childMode: Boolean, account: Any?): Boolean =
        view != null && view === activeView.get() && query == activeQuery && filters == activeFilters &&
            childMode == activeChildMode && account === activeAccount

    /** Call after invalidate/disposal; do not start another subscription for a matching active search. */
    fun begin(view: Any, query: String?, filters: Int, childMode: Boolean, account: Any?): Long {
        activeView = WeakReference(view)
        activeQuery = query
        activeFilters = filters
        activeChildMode = childMode
        activeAccount = account
        return generation
    }
    fun current(token: Long, view: Any?): Boolean = token == generation && view != null && view === activeView.get()
    fun invalidate() {
        generation++
        activeQuery = null
        activeAccount = null
        activeView.clear()
    }
}

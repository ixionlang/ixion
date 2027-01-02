package com.kingmang.ixion.api

/** Identifies declarations that can supply a name to the module export table. */
interface PublicAccess {
    /** Returns the source name used to export this declaration. */
    fun identifier(): String
}
package org.agrfesta.sh.ui.api

import kotlinx.serialization.Serializable

/** A heating schedule with a name, that an area can follow. The app does not read its schedule. */
@Serializable
data class HeatingProfile(val id: String, val name: String)

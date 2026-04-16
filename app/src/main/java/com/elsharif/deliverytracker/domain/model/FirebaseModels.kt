package com.elsharif.deliverytracker.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.GeoPoint
import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val createdAt: Timestamp? = null,
    val isOnline: Boolean = false
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "uid"       to uid,
        "name"      to name,
        "email"     to email,
        "photoUrl"  to photoUrl,
        "createdAt" to createdAt,
        "isOnline"  to isOnline
    )
}

@IgnoreExtraProperties
data class Community(
    val id: String = "",
    val name: String = "",
    val code: String = "",
    val createdBy: String = "",
    val members: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val meetingPoint: GeoPoint? = null,
    val createdAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "id"           to id,
        "name"         to name,
        "code"         to code,
        "createdBy"    to createdBy,
        "members"      to members,
        "memberNames"  to memberNames,
        "meetingPoint" to meetingPoint,
        "createdAt"    to createdAt
    )
}

enum class MessageType { TEXT, LOCATION, MEETING_POINT }

@IgnoreExtraProperties
data class ChatMessage(
    val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPhotoUrl: String = "",
    val text: String = "",
    val timestamp: Timestamp? = null,
    val type: String = MessageType.TEXT.name
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "senderId"       to senderId,
        "senderName"     to senderName,
        "senderPhotoUrl" to senderPhotoUrl,
        "text"           to text,
        "timestamp"      to timestamp,
        "type"           to type
    )
}

@IgnoreExtraProperties
data class MemberLocation(
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val bearing: Float = 0f,
    val speedKmh: Double = 0.0,
    val transportMode: String = TransportMode.WALKING.name,
    val isTracking: Boolean = false,
    val lastUpdated: Timestamp? = null
) {
    fun toLatLng() = LatLng(latitude, longitude)
    fun toMap(): Map<String, Any?> = mapOf(
        "userId"        to userId,
        "displayName"   to displayName,
        "photoUrl"      to photoUrl,
        "latitude"      to latitude,
        "longitude"     to longitude,
        "bearing"       to bearing,
        "speedKmh"      to speedKmh,
        "transportMode" to transportMode,
        "isTracking"    to isTracking,
        "lastUpdated"   to lastUpdated
    )
}

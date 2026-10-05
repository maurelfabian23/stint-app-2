package com.stint.core.model

data class RaceResult(
    val position: Int,
    val positionText: String,
    val points: Float,
    val number: String,
    val driverId: String,
    val code: String,
    val givenName: String,
    val familyName: String,
    val nationality: String,
    val constructorId: String,
    val constructorName: String,
    val status: String,
    val time: String?,
    val fastestLapTime: String?
) {
    val fullName: String get() = "$givenName $familyName"
}

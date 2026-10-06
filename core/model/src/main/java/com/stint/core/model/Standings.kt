package com.stint.core.model

data class DriverStanding(
    val position: Int,
    val positionText: String,
    val points: Float,
    val wins: Int,
    val driverId: String,
    val permanentNumber: String,
    val code: String,
    val givenName: String,
    val familyName: String,
    val nationality: String,
    val constructorId: String,
    val constructorName: String,
    val poles: Int = 0,
    val headshotUrl: String? = null
) {
    val fullName: String get() = "$givenName $familyName"
}

data class ConstructorStanding(
    val position: Int,
    val positionText: String,
    val points: Float,
    val wins: Int,
    val constructorId: String,
    val name: String,
    val nationality: String,
    val poles: Int = 0,
    val logoUrl: String? = null
)

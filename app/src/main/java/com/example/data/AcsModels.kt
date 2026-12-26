package com.example.data

data class ConnectionProfile(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = 23,
    val user: String = "",
    val deviceName: String = "",
    val ssl: Boolean = false,
    val trustAllCerts: Boolean = false,
    val terminalType: String = "IBM-3179-2", // IBM-3179-2 (24x80) or IBM-3477-FC (27x132)
    val codePage: String = "CP037", // CP037 or CP500
    val description: String = ""
)

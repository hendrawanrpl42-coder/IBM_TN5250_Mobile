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

data class SystemStatus(
    val systemName: String,
    val serialNumber: String,
    val releaseLevel: String,
    val cpuUtilization: Float,
    val activeJobsCount: Int,
    val diskSpaceUsedPercent: Float,
    val systemPools: List<SystemPool>,
    val subsystems: List<SubsystemInfo>
)

data class SystemPool(
    val name: String,
    val sizeMb: Long,
    val percentUsed: Float
)

data class SubsystemInfo(
    val name: String,
    val status: String,
    val activeJobs: Int
)

data class SpoolFile(
    val id: String,
    val file: String,
    val user: String,
    val job: String,
    val number: String,
    val pages: Int,
    val status: String,
    val date: String,
    val content: String
)

data class SqlTableResult(
    val columns: List<String>,
    val rows: List<List<String>>
)

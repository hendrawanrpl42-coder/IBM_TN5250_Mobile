package com.example.data

object AcsRepository {
    val defaultProfiles = listOf(
        ConnectionProfile(
            id = "1",
            name = "Production AS/400 (PUB400)",
            host = "pub400.com",
            port = 23,
            user = "QSECOFR",
            ssl = true,
            description = "Main IBM i public development and test LPAR"
        ),
        ConnectionProfile(
            id = "2",
            name = "Staging ERP System",
            host = "staging.as400.internal",
            port = 9470,
            user = "ADMIN",
            ssl = true,
            description = "Enterprise ERP and DB2 staging environment"
        )
    )

    fun getSampleSystemStatus(): SystemStatus {
        return SystemStatus(
            systemName = "PUB400SYS",
            serialNumber = "10-ABCD9",
            releaseLevel = "V7R5M0",
            cpuUtilization = 18.4f,
            activeJobsCount = 1422,
            diskSpaceUsedPercent = 64.2f,
            systemPools = listOf(
                SystemPool("*MACHINE", 4096, 12.0f),
                SystemPool("*BASE", 32768, 45.5f),
                SystemPool("*SHRPOOL1", 8192, 28.1f)
            ),
            subsystems = listOf(
                SubsystemInfo("QCTL", "ACTIVE", 4),
                SubsystemInfo("QBASE", "ACTIVE", 128),
                SubsystemInfo("QINTER", "ACTIVE", 310),
                SubsystemInfo("QBATCH", "ACTIVE", 15),
                SubsystemInfo("QSERVER", "ACTIVE", 89)
            )
        )
    }

    val sampleSpoolFiles = listOf(
        SpoolFile(
            id = "SPL001",
            file = "QPJOBLOG",
            user = "QSECOFR",
            job = "048291/QUSER/QZDASRVINIT",
            number = "1",
            pages = 4,
            status = "RDY",
            date = "2026-12-26",
            content = "JOB LOG\nJob 048291/QUSER/QZDASRVINIT started on system PUB400SYS at 04:41:00.\nCPF1124: Job 048291/QUSER/QZDASRVINIT started.\nCPC2191: Library QGPL added to library list.\nCPIAD09: DB2 query successfully optimized."
        ),
        SpoolFile(
            id = "SPL002",
            file = "QSYSPRT",
            user = "QSECOFR",
            job = "048292/ADMIN/QPADEV0001",
            number = "2",
            pages = 12,
            status = "RDY",
            date = "2026-12-26",
            content = "MONTHLY SALES SUMMARY REPORT\n=========================================\nRegion       Sales ($)     Growth (%)\n-----------------------------------------\nNorth        $1,450,200    +12.4%\nSouth          $980,450     +8.1%\nEast         $2,120,000    +15.3%\nWest         $1,890,300    +10.9%\n=========================================\nTotal Sales: $6,440,950    +11.8%"
        ),
        SpoolFile(
            id = "SPL003",
            file = "INVENTORY",
            user = "SYSADMIN",
            job = "048305/BATCH/INVMON",
            number = "1",
            pages = 25,
            status = "PEND",
            date = "2026-12-25",
            content = "DAILY INVENTORY STOCK REPORT\nItem ID    Description          Qty    Status\n--------------------------------------------\nITM-101    Widget Standard      452    OK\nITM-102    Heavy Bracket        12     LOW STOCK\nITM-103    Copper Wire 50m      890    OK\nITM-104    Control Module        3     CRITICAL"
        )
    )

    fun runSql(query: String): SqlTableResult {
        val upper = query.trim().uppercase()
        return if (upper.contains("CUSTOMER") || upper.contains("CUST")) {
            SqlTableResult(
                columns = listOf("CUSTNO", "NAME", "CITY", "CREDIT_LIMIT"),
                rows = listOf(
                    listOf("C001", "Acme Industries", "Chicago", "$50,000"),
                    listOf("C002", "Global Tech Corp", "New York", "$120,000"),
                    listOf("C003", "Summit Logistics", "Denver", "$35,000"),
                    listOf("C004", "Pacific Trading", "Seattle", "$75,000")
                )
            )
        } else if (upper.contains("ITEM") || upper.contains("PRODUCT")) {
            SqlTableResult(
                columns = listOf("ITEMNO", "DESC", "PRICE", "QTY_ON_HAND"),
                rows = listOf(
                    listOf("A100", "Power Supply 500W", "$125.00", "42"),
                    listOf("A101", "Logic Board Gen 3", "$340.00", "18"),
                    listOf("A102", "LCD Display Panel", "$210.00", "9")
                )
            )
        } else {
            SqlTableResult(
                columns = listOf("MSGID", "SEV", "MESSAGE_TEXT", "TIMESTAMP"),
                rows = listOf(
                    listOf("CPF0001", "00", "Command completed successfully.", "12:44:10"),
                    listOf("CPI1125", "20", "Job ended normally.", "12:40:15"),
                    listOf("CPF9897", "40", "Communication error occurred.", "11:22:04")
                )
            )
        }
    }
}

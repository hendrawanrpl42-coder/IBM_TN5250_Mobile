package com.example.ui.sql

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AcsRepository
import com.example.data.SqlTableResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SqlConsoleScreen() {
    var queryInput by remember { mutableStateOf("SELECT * FROM CUSTOMERS") }
    var queryResult by remember { mutableStateOf<SqlTableResult?>(AcsRepository.runSql(queryInput)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("DB2 SQL Query Console") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = queryInput,
                onValueChange = { queryInput = it },
                label = { Text("SQL Statement (DB2 for i)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .testTag("sql_input_field"),
                maxLines = 5
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        queryInput = "SELECT * FROM CUSTOMERS"
                        queryResult = AcsRepository.runSql(queryInput)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Load Customers")
                }
                Button(
                    onClick = {
                        queryInput = "SELECT * FROM ITEMS"
                        queryResult = AcsRepository.runSql(queryInput)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Load Items")
                }
                Button(
                    onClick = {
                        queryResult = AcsRepository.runSql(queryInput)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("run_sql_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Run")
                }
            }

            Text(
                text = "Query Results",
                style = MaterialTheme.typography.titleMedium
            )

            queryResult?.let { result ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val horizontalScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .horizontalScroll(horizontalScrollState)
                    ) {
                        // Header row
                        Row(modifier = Modifier.fillMaxWidth()) {
                            result.columns.forEach { col ->
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .width(130.dp)
                                        .padding(4.dp)
                                ) {
                                    Text(
                                        text = col,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(result.rows) { row ->
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    row.forEach { cell ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier
                                                .width(130.dp)
                                                .padding(4.dp)
                                        ) {
                                            Text(
                                                text = cell,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

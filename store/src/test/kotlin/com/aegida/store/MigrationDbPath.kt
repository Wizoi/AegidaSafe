package com.aegida.store

import androidx.test.platform.app.InstrumentationRegistry

/**
 * Room 2.7+ MigrationTestHelper refuses a bare database name here ("configured to open a database named X but the full path was
 * requested"); the full path of the same file is accepted, and Room.databaseBuilder reaches the same file by its bare name.
 */
fun migrationDbPath(name: String): String = InstrumentationRegistry.getInstrumentation().targetContext.getDatabasePath(name).absolutePath

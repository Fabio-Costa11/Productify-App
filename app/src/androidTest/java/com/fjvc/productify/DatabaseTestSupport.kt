package com.fjvc.productify

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.Rule
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Base class for the DAO tests: each test gets a new in-memory AppDatabase,
 * with the same schema, TypeConverters and foreign keys as the app.
 */
abstract class DatabaseTest {

    // Runs Architecture Components tasks synchronously, so LiveData can be observed in the test.
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    protected lateinit var db: AppDatabase

    @Before
    fun createDatabase() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries() // with the rule above, the test thread counts as "main"
            .build()
    }

    @After
    fun closeDatabase() {
        db.close()
    }
}

/** First value emitted by the LiveData (waits up to [timeoutSeconds] seconds). */
fun <T> LiveData<T>.getOrAwaitValue(timeoutSeconds: Long = 2): T =
    awaitValue(timeoutSeconds) { true }

/** First value emitted by the LiveData that matches [predicate] (waits up to [timeoutSeconds] seconds). */
fun <T> LiveData<T>.awaitValue(timeoutSeconds: Long = 2, predicate: (T) -> Boolean): T {
    var result: Any? = NO_VALUE
    val latch = CountDownLatch(1)
    val observer = Observer<T> { value ->
        if (result === NO_VALUE && predicate(value)) {
            result = value
            latch.countDown()
        }
    }
    observeForever(observer)
    try {
        if (!latch.await(timeoutSeconds, TimeUnit.SECONDS)) {
            throw TimeoutException("LiveData did not emit the expected value within $timeoutSeconds s (last: $value)")
        }
    } finally {
        removeObserver(observer)
    }
    @Suppress("UNCHECKED_CAST")
    return result as T
}

private val NO_VALUE = Any()

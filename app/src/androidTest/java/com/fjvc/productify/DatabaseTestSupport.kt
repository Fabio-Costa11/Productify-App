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
 * Base dos testes dos DAOs: cada teste recebe uma AppDatabase nova, em memória,
 * com o mesmo esquema, TypeConverters e chaves estrangeiras da app.
 */
abstract class DatabaseTest {

    // Executa as tarefas dos Architecture Components de forma síncrona, para observar LiveData no teste.
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    protected lateinit var db: AppDatabase

    @Before
    fun createDatabase() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries() // com a regra acima, a thread do teste conta como "main"
            .build()
    }

    @After
    fun closeDatabase() {
        db.close()
    }
}

/** Primeiro valor emitido pelo LiveData (espera até [timeoutSeconds] segundos). */
fun <T> LiveData<T>.getOrAwaitValue(timeoutSeconds: Long = 2): T =
    awaitValue(timeoutSeconds) { true }

/** Primeiro valor emitido pelo LiveData que cumpre [predicate] (espera até [timeoutSeconds] segundos). */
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
            throw TimeoutException("O LiveData não emitiu o valor esperado em $timeoutSeconds s (último: $value)")
        }
    } finally {
        removeObserver(observer)
    }
    @Suppress("UNCHECKED_CAST")
    return result as T
}

private val NO_VALUE = Any()

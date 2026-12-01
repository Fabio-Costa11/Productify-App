package com.fjvc.productify

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext appContext: Context,
        categoryDaoProvider: Provider<CategoryDao>
    ): AppDatabase {
        return Room.databaseBuilder(
            appContext,
            AppDatabase::class.java,
            "productify_database"
        )
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .addCallback(object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                // REMOVIDO: Nenhuma categoria será pré-populada para uma base de dados limpa.
                // CoroutineScope(Dispatchers.IO).launch {
                //     populateDatabase(categoryDaoProvider.get())
                // }
            }
        })
        .build()
    }

    // REMOVIDO: A função populateDatabase já não é necessária, pois não pré-populamos nada.
    // private suspend fun populateDatabase(categoryDao: CategoryDao) {
    //    categoryDao.insert(Category(name = "Trabalho"))
    //    categoryDao.insert(Category(name = "Pessoal"))
    //    categoryDao.insert(Category(name = "Estudos"))
    // }

    @Provides
    fun provideCategoryDao(appDatabase: AppDatabase): CategoryDao {
        return appDatabase.categoryDao()
    }

    @Provides
    fun provideTaskDao(appDatabase: AppDatabase): TaskDao {
        return appDatabase.taskDao()
    }

    @Provides
    fun provideHabitDao(appDatabase: AppDatabase): HabitDao {
        return appDatabase.habitDao()
    }

    @Provides
    fun provideCompletedTaskDao(appDatabase: AppDatabase): CompletedTaskDao {
        return appDatabase.completedTaskDao()
    }
}
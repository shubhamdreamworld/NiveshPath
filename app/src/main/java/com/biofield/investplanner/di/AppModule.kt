package com.biofield.investplanner.di

import android.content.Context
import androidx.room.Room
import com.biofield.investplanner.data.db.AppDatabase
import com.biofield.investplanner.data.db.CashFlowDao
import com.biofield.investplanner.data.db.GoalDao
import com.biofield.investplanner.data.db.HoldingDao
import com.biofield.investplanner.data.db.LearnDao
import com.biofield.investplanner.data.db.LoanDao
import com.biofield.investplanner.data.db.ProfileDao
import com.biofield.investplanner.data.db.ReminderDao
import com.biofield.investplanner.data.db.TaxDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun db(@ApplicationContext ctx: Context): AppDatabase =
        Room.databaseBuilder(ctx, AppDatabase::class.java, "niveshpath.db").fallbackToDestructiveMigration(false).build()

    @Provides fun profileDao(db: AppDatabase): ProfileDao = db.profileDao()
    @Provides fun cashFlowDao(db: AppDatabase): CashFlowDao = db.cashFlowDao()
    @Provides fun loanDao(db: AppDatabase): LoanDao = db.loanDao()
    @Provides fun goalDao(db: AppDatabase): GoalDao = db.goalDao()
    @Provides fun holdingDao(db: AppDatabase): HoldingDao = db.holdingDao()
    @Provides fun taxDao(db: AppDatabase): TaxDao = db.taxDao()
    @Provides fun learnDao(db: AppDatabase): LearnDao = db.learnDao()
    @Provides fun reminderDao(db: AppDatabase): ReminderDao = db.reminderDao()
}

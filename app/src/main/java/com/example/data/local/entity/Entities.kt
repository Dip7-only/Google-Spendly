package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "family_members")
data class FamilyMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val relationship: String,
    val avatarColorHex: Long,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String, // EXPENSE | INCOME
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean = false
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["dateEpochDay"]),
        Index(value = ["categoryId"]),
        Index(value = ["memberId"]),
        Index(value = ["importHash"]),
        Index(value = ["walletId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // EXPENSE | INCOME
    val amountMinor: Long,
    val categoryId: Long,
    val memberId: Long,
    val paymentMethod: String,
    val walletId: Long? = null,
    val noteEncrypted: String,
    val dateEpochDay: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val importHash: String? = null
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["monthKey", "categoryId"])]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val monthKey: String,
    val categoryId: Long?, // null = overall monthly budget
    val limitMinor: Long,
    val updatedAt: Long
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetMinor: Long,
    val savedMinor: Long,
    val monthlyTargetMinor: Long = 0L,
    val targetDateEpochDay: Long? = null,
    val isEmergencyFund: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "monthly_recaps")
data class MonthlyRecapEntity(
    @PrimaryKey val monthKey: String,
    val aiAnalysisJson: String,
    val isManualGeneration: Boolean,
    val generatedAtMillis: Long
)

package com.leftovers.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Category::class, Transaction::class, Recurring::class, Goal::class, GoalDeposit::class,
        Account::class, Transfer::class, SmsSuggestion::class, Debt::class, DeletedTransaction::class,
        SeenMessage::class, ShoppingItem::class, RepeatingTransfer::class, BalanceCorrection::class,
    ],
    version = 44,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun recurringDao(): RecurringDao
    abstract fun goalDao(): GoalDao
    abstract fun accountDao(): AccountDao
    abstract fun transferDao(): TransferDao
    abstract fun smsDao(): SmsDao
    abstract fun backupDao(): BackupDao
    abstract fun debtDao(): DebtDao
    abstract fun deletedDao(): DeletedDao
    abstract fun shoppingDao(): ShoppingDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "leftovers.db")
                .addCallback(SeedCategories)
                .addMigrations(*ALL_MIGRATIONS)
                .build()
    }
}

/** v34: subscriptions every so many days or weeks, not only by the month (#89, #91). */
/** v35: what kind each account is (money, investments, things, a card or loan), and entries not paid yet. */
/** An end date for subscriptions and repeating transfers (#97). */
/** Corrections to an account's balance (#104), kept as their own records, out of budgets and totals. */
/** How many days an entry is bought to last (#106), for Safe to spend: 1, all on its day, for everything there is. */
/** v44: spending a friend paid for you, worded so instead of as a bill still to pay. */
private val MIGRATION_43_44 = object : Migration(43, 44) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `debts` ADD COLUMN `paidFor` INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_42_43 = object : Migration(42, 43) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `lastsDays` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `deleted_transactions` ADD COLUMN `lastsDays` INTEGER NOT NULL DEFAULT 1")
    }
}

private val MIGRATION_41_42 = object : Migration(41, 42) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `balance_corrections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `accountId` INTEGER NOT NULL, " +
                "`amountMinor` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `nativeMinor` INTEGER, " +
                "FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_corrections_accountId` ON `balance_corrections` (`accountId`)")
    }
}

/** A currency for each savings goal and shopping item (#101), when it isn't the app's. */
private val MIGRATION_40_41 = object : Migration(40, 41) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `goals` ADD COLUMN `currency` TEXT")
        db.execSQL("ALTER TABLE `shopping_items` ADD COLUMN `currency` TEXT")
    }
}

private val MIGRATION_39_40 = object : Migration(39, 40) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `bag` TEXT")
        db.execSQL("ALTER TABLE `deleted_transactions` ADD COLUMN `bag` TEXT")
    }
}

private val MIGRATION_38_39 = object : Migration(38, 39) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `recurring` ADD COLUMN `endsOn` TEXT")
        db.execSQL("ALTER TABLE `repeating_transfers` ADD COLUMN `endsOn` TEXT")
    }
}

private val MIGRATION_37_38 = object : Migration(37, 38) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `repeating_transfers` ADD COLUMN `once` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `repeating_transfers` ADD COLUMN `whole` INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_36_37 = object : Migration(36, 37) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `sms_suggestions` ADD COLUMN `currency` TEXT")
        db.execSQL("ALTER TABLE `sms_suggestions` ADD COLUMN `move` TEXT")
        db.execSQL("ALTER TABLE `sms_suggestions` ADD COLUMN `toDigits` TEXT")
    }
}

private val MIGRATION_35_36 = object : Migration(35, 36) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `categories` ADD COLUMN `position` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `categories` ADD COLUMN `favourite` INTEGER NOT NULL DEFAULT 0")
        // The order they had, by when they were made, as the starting order.
        db.execSQL("UPDATE `categories` SET `position` = `id`")
    }
}

private val MIGRATION_34_35 = object : Migration(34, 35) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `accounts` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'cash'")
        db.execSQL("ALTER TABLE `debts` ADD COLUMN `unpaid` INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_33_34 = object : Migration(33, 34) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `recurring` ADD COLUMN `everyDays` INTEGER NOT NULL DEFAULT 0")
    }
}

/** v32: things bought from the shopping list are kept a while, for Buy again and last time's prices. */
/** v33: a transfer's amount in an account's own currency, and transfers that repeat. */
private val MIGRATION_32_33 = object : Migration(32, 33) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `transfers` ADD COLUMN `fromNativeMinor` INTEGER")
        db.execSQL("ALTER TABLE `transfers` ADD COLUMN `toNativeMinor` INTEGER")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `repeating_transfers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fromAccountId` INTEGER NOT NULL, " +
                "`toAccountId` INTEGER NOT NULL, `amountMinor` INTEGER NOT NULL, `dayOfMonth` INTEGER NOT NULL, `startMonth` TEXT NOT NULL, " +
                "`lastPostedMonth` TEXT, `everyMonths` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`fromAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`toAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_repeating_transfers_fromAccountId` ON `repeating_transfers` (`fromAccountId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_repeating_transfers_toAccountId` ON `repeating_transfers` (`toAccountId`)")
    }
}

private val MIGRATION_31_32 = object : Migration(31, 32) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `shopping_items` ADD COLUMN `boughtAt` INTEGER")
    }
}

/** v31: the shopping list. */
private val MIGRATION_30_31 = object : Migration(30, 31) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `shopping_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`quantity` REAL NOT NULL, `unit` TEXT NOT NULL, `rateMinor` INTEGER, `link` TEXT, `inCart` INTEGER NOT NULL, " +
                "`position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
    }
}

/** v30: subscriptions marked paid by hand (#64), and details on an entry beyond its name (#62). */
private val MIGRATION_29_30 = object : Migration(29, 30) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `recurring` ADD COLUMN `manual` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `details` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `deleted_transactions` ADD COLUMN `details` TEXT NOT NULL DEFAULT ''")
    }
}

/** v25 links money owed from a bill split with people to the expense it came from (#36). */
/** v29: a category can be hidden from adding without deleting it (#56); money owed received from a friend's app. */
private val MIGRATION_28_29 = object : Migration(28, 29) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `categories` ADD COLUMN `hidden` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `debts` ADD COLUMN `sharedId` TEXT")
    }
}

/** v28: accounts in the order the user puts them (#47). */
private val MIGRATION_27_28 = object : Migration(27, 28) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `accounts` ADD COLUMN `position` INTEGER NOT NULL DEFAULT 0")
        // In the order they were made, as before.
        db.execSQL("UPDATE `accounts` SET `position` = (SELECT COUNT(*) FROM `accounts` b WHERE b.id < `accounts`.id)")
    }
}

/** v27: the day a lent or borrowed entry was paid back, to show on it. */
private val MIGRATION_26_27 = object : Migration(26, 27) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `debts` ADD COLUMN `settledOn` INTEGER")
    }
}

/** v26: lent or borrowed with the amount not known yet, kept as a reminder (#36). */
private val MIGRATION_25_26 = object : Migration(25, 26) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `debts` ADD COLUMN `pending` INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_24_25 = object : Migration(24, 25) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `debts` ADD COLUMN `splitOf` INTEGER")
    }
}

/** v24 remembers which bill a deleted entry was part of, so a split bill restores as one bill. */
private val MIGRATION_23_24 = object : Migration(23, 24) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `deleted_transactions` ADD COLUMN `splitOf` INTEGER")
    }
}

/** v23 links the parts of a split bill to the entry they were split from (#36). */
private val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `splitOf` INTEGER")
    }
}

/** v22 puts spending categories in 50/30/20 buckets (#39). */
private val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `categories` ADD COLUMN `bucket` TEXT")
    }
}

/** v21 lets a goal have more than one shop's link (#goal links). */
private val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `goals` ADD COLUMN `moreLinks` TEXT")
    }
}

/** v20 lets recurring income be interest, a rate on an account's balance (#32). */
private val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `recurring` ADD COLUMN `ratePercent` TEXT")
    }
}

/** v19 lets an account be left out of the budget or of the All accounts balance (#33). */
private val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `accounts` ADD COLUMN `outOfBudget` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `accounts` ADD COLUMN `outOfTotal` INTEGER NOT NULL DEFAULT 0")
    }
}

/** v18 lets an account have its own currency (#30). */
private val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `accounts` ADD COLUMN `currency` TEXT")
        db.execSQL("ALTER TABLE `accounts` ADD COLUMN `openingNative` INTEGER")
    }
}

/** v17 marks money paid back, so part of what's owed can be paid at a time, and gives goals a product link. */
private val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `debts` ADD COLUMN `repayment` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `goals` ADD COLUMN `link` TEXT")
        db.execSQL("ALTER TABLE `goals` ADD COLUMN `linkPriceMinor` INTEGER")
        db.execSQL("ALTER TABLE `goals` ADD COLUMN `linkCheckedAt` INTEGER")
    }
}

/** v16 records which account lent or borrowed money came out of or went into, so it moves that balance. */
private val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `debts` ADD COLUMN `accountId` INTEGER")
    }
}

/** v15 keeps the original amount and currency of entries spent abroad (travel mode). */
private val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (table in listOf("transactions", "deleted_transactions")) {
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `foreignMinor` INTEGER")
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `foreignCurrency` TEXT")
        }
    }
}

/** v14 remembers which account a detected payment matched (by last digits or by the account's name). */
private val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `sms_suggestions` ADD COLUMN `accountId` INTEGER")
    }
}

/**
 * v13 remembers messages that already became suggestions (so dismissed ones don't come back) and marks
 * suggestions that are money coming in.
 */
private val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `seen_messages` (`hash` TEXT NOT NULL, `seenAt` INTEGER NOT NULL, PRIMARY KEY(`hash`))")
        db.execSQL("ALTER TABLE `sms_suggestions` ADD COLUMN `isIncome` INTEGER NOT NULL DEFAULT 0")
        // Suggestions still waiting count as seen, so they can't be added twice either.
        db.execSQL("INSERT OR IGNORE INTO `seen_messages` (`hash`, `seenAt`) SELECT `body`, `receivedAt` FROM `sms_suggestions` WHERE length(`body`) = 64")
    }
}

/** v12 lets SMS payments go to the matching account, by its last digits. */
private val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `accounts` ADD COLUMN `smsDigits` TEXT")
        db.execSQL("ALTER TABLE `sms_suggestions` ADD COLUMN `accountDigits` TEXT")
    }
}

/** v11 lets money lent or borrowed carry a photo. */
private val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `debts` ADD COLUMN `receiptPath` TEXT")
    }
}

/** v10 lets a subscription or recurring income go to a chosen account. */
private val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `recurring` ADD COLUMN `accountId` INTEGER")
    }
}

/** v9 keeps deleted entries so they can be restored. */
private val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `deleted_transactions` (`id` INTEGER NOT NULL, `amountMinor` INTEGER NOT NULL, " +
                "`type` TEXT NOT NULL, `categoryId` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `note` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `accountId` INTEGER, `receiptPath` TEXT, `deletedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
    }
}

/** v8 lets detected payments come from email as well as SMS. */
private val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `sms_suggestions` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'sms'")
    }
}

/** v7 adds money lent and borrowed. */
private val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `debts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `person` TEXT NOT NULL, " +
                "`amountMinor` INTEGER NOT NULL, `note` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, `settled` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL)",
        )
    }
}

/** v2 adds recurring payments and savings goals. Existing data is kept. */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recurring` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `type` TEXT NOT NULL, `categoryId` INTEGER NOT NULL, " +
                "`dayOfMonth` INTEGER NOT NULL, `startMonth` TEXT NOT NULL, `lastPostedMonth` TEXT, `active` INTEGER NOT NULL, " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_categoryId` ON `recurring` (`categoryId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`emoji` TEXT NOT NULL, `color` INTEGER NOT NULL, `targetMinor` INTEGER NOT NULL, `targetMonth` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goal_deposits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`goalId` INTEGER NOT NULL, `amountMinor` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_deposits_goalId` ON `goal_deposits` (`goalId`)")
    }
}

/** v4 adds accounts, transfers, receipt photos and SMS suggestions. Existing entries go to "Cash". */
/** v6 adds yearly subscriptions; existing ones stay monthly. */
private val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `recurring` ADD COLUMN `everyMonths` INTEGER NOT NULL DEFAULT 1")
    }
}

/** v5 lets income categories add to the month's budget; on for everything except Salary. */
private val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `categories` ADD COLUMN `addsToBudget` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE `categories` SET `addsToBudget` = 1 WHERE `type` = 'INCOME' AND `name` <> 'Salary'")
    }
}

private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`icon` TEXT NOT NULL, `color` INTEGER NOT NULL, `openingMinor` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `transfers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fromAccountId` INTEGER NOT NULL, " +
                "`toAccountId` INTEGER NOT NULL, `amountMinor` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `note` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, FOREIGN KEY(`fromAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`toAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_fromAccountId` ON `transfers` (`fromAccountId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_toAccountId` ON `transfers` (`toAccountId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sms_suggestions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amountMinor` INTEGER NOT NULL, " +
                "`merchant` TEXT NOT NULL, `sender` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, `body` TEXT NOT NULL, `receivedAt` INTEGER NOT NULL)",
        )
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `accountId` INTEGER")
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `receiptPath` TEXT")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)")
        seedAccounts(db)
        db.execSQL("UPDATE transactions SET accountId = 1")
    }
}

private fun seedAccounts(db: SupportSQLiteDatabase) {
    val now = System.currentTimeMillis()
    DefaultAccounts.forEach { a ->
        db.execSQL(
            "INSERT INTO accounts (name, icon, color, openingMinor, createdAt) VALUES (?, ?, ?, 0, ?)",
            arrayOf<Any>(a.name, a.icon, a.color, now),
        )
    }
}

val DefaultAccounts = listOf(
    Account(name = "Cash", icon = "banknote", color = Palette.MINT),
    Account(name = "Bank", icon = "landmark", color = Palette.SKY),
)

internal object SeedCategories : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        seedAccounts(db)
        DefaultCategories.forEach { c ->
            db.execSQL(
                "INSERT INTO categories (name, emoji, color, type, addsToBudget) VALUES (?, ?, ?, ?, ?)",
                arrayOf<Any>(c.name, c.emoji, c.color, c.type.name, if (c.addsToBudget) 1 else 0),
            )
        }
    }
}

/** v3 swaps emoji for line icons and moves colours to the refined palette. No schema change. */
private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        LegacyEmojiToIcon.forEach { (emoji, key) ->
            db.execSQL("UPDATE categories SET emoji = ? WHERE emoji = ?", arrayOf<Any>(key, emoji))
            db.execSQL("UPDATE goals SET emoji = ? WHERE emoji = ?", arrayOf<Any>(key, emoji))
        }
        LegacyColorToPalette.forEach { (old, new) ->
            db.execSQL("UPDATE categories SET color = ? WHERE color = ?", arrayOf<Any>(new, old))
            db.execSQL("UPDATE goals SET color = ? WHERE color = ?", arrayOf<Any>(new, old))
        }
        db.execSQL("UPDATE transactions SET note = replace(note, '🔁 ', '') WHERE note LIKE '🔁 %'")
    }
}

private val LegacyEmojiToIcon = mapOf(
    "🍔" to "utensils", "🍕" to "utensils", "☕" to "coffee", "🛒" to "shopping-cart", "🚕" to "taxi",
    "⛽" to "fuel", "🚌" to "bus", "🛍️" to "shopping-bag", "👕" to "shirt", "🧾" to "receipt", "💡" to "zap",
    "📱" to "smartphone", "🏠" to "house", "🔧" to "wrench", "🎬" to "clapperboard", "🎮" to "gamepad",
    "🎵" to "music", "💊" to "heart-pulse", "🏋️" to "dumbbell", "📚" to "graduation-cap", "✈️" to "plane",
    "🏨" to "building", "🎁" to "gift", "🐶" to "paw", "👶" to "baby", "💄" to "sparkles", "🍺" to "beer",
    "🚬" to "package", "💳" to "credit-card", "📦" to "package", "💼" to "briefcase", "💻" to "laptop",
    "📈" to "trending-up", "🎉" to "party", "💰" to "coins", "🏦" to "landmark", "🪙" to "coins", "🧧" to "gift",
    "🖥️" to "monitor", "🚗" to "car", "🏍️" to "bike", "💍" to "gem", "🎓" to "graduation-cap",
    "📷" to "camera", "🎸" to "guitar", "🛡️" to "shield",
)

private val LegacyColorToPalette = mapOf(
    0xFFFF7043 to Palette.PEACH, 0xFFEF5350 to Palette.CORAL, 0xFFEC407A to Palette.ROSE,
    0xFFAB47BC to Palette.LILAC, 0xFF7E57C2 to Palette.IRIS, 0xFF5C6BC0 to Palette.IRIS,
    0xFF42A5F5 to Palette.SKY, 0xFF29B6F6 to Palette.TEAL, 0xFF26A69A to Palette.TEAL,
    0xFF66BB6A to Palette.MINT, 0xFF9CCC65 to Palette.LIME, 0xFFFFCA28 to Palette.AMBER,
    0xFFFFB300 to Palette.AMBER, 0xFF8D6E63 to Palette.SAND, 0xFF78909C to Palette.SLATE,
    0xFF43A047 to Palette.MINT, 0xFF00ACC1 to Palette.SKY, 0xFF7CB342 to Palette.LIME,
    0xFF8E24AA to Palette.LILAC,
)

/** Soft colours tuned to sit on dark glass without shouting. */
object Palette {
    const val PEACH = 0xFFF4A68AL
    const val AMBER = 0xFFF2C46DL
    const val LIME = 0xFFC8E07AL
    const val MINT = 0xFF7FD9A8L
    const val TEAL = 0xFF6FD0D0L
    const val SKY = 0xFF7DB7F5L
    const val IRIS = 0xFF9C9CF8L
    const val LILAC = 0xFFC59AF2L
    const val ROSE = 0xFFF291B4L
    const val CORAL = 0xFFF27E7EL
    const val SAND = 0xFFD9B99BL
    const val SLATE = 0xFFA3AEBDL

    val all = listOf(PEACH, AMBER, LIME, MINT, TEAL, SKY, IRIS, LILAC, ROSE, CORAL, SAND, SLATE)
}

val DefaultCategories = listOf(
    Category(name = "Food & Dining", emoji = "utensils", color = Palette.PEACH, type = TxType.EXPENSE),
    Category(name = "Groceries", emoji = "shopping-cart", color = Palette.MINT, type = TxType.EXPENSE),
    Category(name = "Transport", emoji = "taxi", color = Palette.SKY, type = TxType.EXPENSE),
    Category(name = "Shopping", emoji = "shopping-bag", color = Palette.ROSE, type = TxType.EXPENSE),
    Category(name = "Bills & Utilities", emoji = "receipt", color = Palette.AMBER, type = TxType.EXPENSE),
    Category(name = "Rent", emoji = "house", color = Palette.SAND, type = TxType.EXPENSE),
    Category(name = "Entertainment", emoji = "clapperboard", color = Palette.LILAC, type = TxType.EXPENSE),
    Category(name = "Health", emoji = "heart-pulse", color = Palette.CORAL, type = TxType.EXPENSE),
    Category(name = "Education", emoji = "graduation-cap", color = Palette.IRIS, type = TxType.EXPENSE),
    Category(name = "Travel", emoji = "plane", color = Palette.TEAL, type = TxType.EXPENSE),
    Category(name = "Gifts", emoji = "gift", color = Palette.LIME, type = TxType.EXPENSE),
    Category(name = "Other", emoji = "package", color = Palette.SLATE, type = TxType.EXPENSE),
    Category(name = "Salary", emoji = "briefcase", color = Palette.MINT, type = TxType.INCOME),
    Category(name = "Freelance", emoji = "laptop", color = Palette.SKY, type = TxType.INCOME, addsToBudget = true),
    Category(name = "Investments", emoji = "trending-up", color = Palette.LIME, type = TxType.INCOME, addsToBudget = true),
    Category(name = "Gifts", emoji = "party", color = Palette.AMBER, type = TxType.INCOME, addsToBudget = true),
    Category(name = "Other", emoji = "coins", color = Palette.LILAC, type = TxType.INCOME, addsToBudget = true),
)

/** Every upgrade step, oldest first; also used by the migration tests. */
internal val ALL_MIGRATIONS: Array<Migration>
    get() = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39, MIGRATION_39_40, MIGRATION_40_41, MIGRATION_41_42, MIGRATION_42_43, MIGRATION_43_44)

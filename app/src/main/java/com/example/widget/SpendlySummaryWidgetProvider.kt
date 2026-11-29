package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.SpendlyApplication
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.domain.util.FinanceCalculators
import com.example.domain.util.MoneyFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.YearMonth

class SpendlySummaryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgetsNow(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun requestRefresh(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, SpendlySummaryWidgetProvider::class.java)
            val ids = appWidgetManager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { updateWidgetsNow(context, appWidgetManager, ids) }
            }
        }

        private suspend fun updateWidgetsNow(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val app = context.applicationContext as? SpendlyApplication ?: return
            val repo = app.container.repository
            val settings = repo.settingsFlow.first()
            val txs = repo.transactionsWithDetailsFlow.first()
            val wallets = repo.walletsFlow.first()
            val transfers = repo.walletTransfersFlow.first()

            val ym = YearMonth.now()
            val (start, end) = DateUtils.monthRange(ym)
            val monthTxs = txs.filter { it.transaction.dateEpochDay in start..end }
            val monthIncome = monthTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
            val monthExpense = monthTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }

            val walletSummaries = FinanceCalculators.computeWalletBalances(wallets, txs, transfers)
            val totalBalance = if (walletSummaries.isNotEmpty()) {
                walletSummaries.sumOf { it.currentBalanceMinor }
            } else {
                txs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor } -
                    txs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            appWidgetIds.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_spendly_summary).apply {
                    setTextViewText(R.id.widget_month, DateUtils.formatShortMonth(ym))
                    setTextViewText(R.id.widget_balance_value, MoneyFormatter.format(totalBalance, settings.currency))
                    setTextViewText(R.id.widget_income_value, MoneyFormatter.format(monthIncome, settings.currency))
                    setTextViewText(R.id.widget_expense_value, MoneyFormatter.format(monthExpense, settings.currency))
                    setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}

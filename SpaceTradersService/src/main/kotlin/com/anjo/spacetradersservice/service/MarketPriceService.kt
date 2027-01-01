package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.generated.models.Market
import com.anjo.spacetradersservice.model.MarketPrice
import com.anjo.spacetradersservice.repository.MarketPriceRepository
import com.anjo.spacetradersservice.utils.systemOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionOperations
import java.time.Instant

@Service
class MarketPriceService(
    private val repository: MarketPriceRepository,
    private val transactions: TransactionOperations,
) {
    private val recording = Mutex()

    suspend fun record(market: Market) {
        val goods = market.tradeGoods
        if (goods.isNullOrEmpty()) return
        changing {
            val now = Instant.now()
            val known = repository.findByWaypointSymbol(market.symbol).associateBy { it.tradeSymbol }
            val prices =
                goods.map { good ->
                    known[good.symbol.value]?.apply { update(good, now) }
                        ?: MarketPrice(systemOf(market.symbol), market.symbol, good.symbol.value, good, now)
                }
            repository.saveAll(prices)
        }
    }

    suspend fun inSystem(systemSymbol: String): List<MarketPrice> =
        withContext(Dispatchers.IO) { repository.findBySystemSymbol(systemSymbol) }

    suspend fun forgetBefore(moment: Instant) = changing { repository.deleteByObservedAtBefore(moment) }

    private suspend fun changing(change: () -> Unit) =
        recording.withLock {
            withContext(Dispatchers.IO) { transactions.executeWithoutResult { change() } }
        }
}

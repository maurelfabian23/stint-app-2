package com.stint.core.common.coroutines

import kotlinx.coroutines.CancellationException

/**
 * Like [runCatching], but never swallows [CancellationException].
 *
 * The standard `runCatching` also catches cancellation, which breaks structured concurrency:
 * a cancelled coroutine would keep running (e.g. continue into fallbacks or write to the DB).
 */
inline fun <T> suspendRunCatching(block: () -> T): kotlin.Result<T> =
    try {
        kotlin.Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        kotlin.Result.failure(e)
    }

package dev.aura.os

import org.junit.Assert.*
import org.junit.Test

class ModelBudgetTest {
    @Test fun headroom() {
        val mb=1048576L
        assertEquals(0,ModelBudget.threads(1000*mb,100*mb,true))
        assertEquals(0,ModelBudget.threads(419*mb,100*mb,false))
        assertEquals(1,ModelBudget.threads(420*mb,100*mb,false))
        assertEquals(2,ModelBudget.threads(868*mb,100*mb,false))
        assertEquals(0,ModelBudget.threads(0,1,false))
    }
    @Test fun noConcurrentNativeModels() {
        assertNull(ModelBudget.acquire(0))
        val lease = checkNotNull(ModelBudget.acquire(1))
        lease.use { assertNull(ModelBudget.acquire(2)) }
        checkNotNull(ModelBudget.acquire(2)).use {
            lease.close()
            assertNull(ModelBudget.acquire(1))
        }
    }
}

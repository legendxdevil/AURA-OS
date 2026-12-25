package dev.aura.os
import org.junit.Test
import org.junit.Assert.*

class TaskPlanTest {
    @Test fun ordered() {
        assertEquals(listOf("battery status","time batao","open camera","wifi settings"),
            TaskPlan.parse("battery phir time batao aur camera kholo and then wifi settings"))
        assertEquals(listOf("time batao","battery status"),TaskPlan.parse("समय और बैटरी"))
    }
    @Test fun neverPartial() {
        for (q in listOf("time and delete files", "camera mat kholo aur time", "time aur time batao",
            "open camera and camera kholo","time or battery","time and battery and wifi settings and display settings and open camera",
            "time and recall city","time and battery and", "time then wifi on")) assertNull(q,TaskPlan.parse(q))
    }
}

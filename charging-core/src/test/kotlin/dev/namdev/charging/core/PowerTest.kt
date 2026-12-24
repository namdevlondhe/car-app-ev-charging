package dev.namdev.charging.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PowerTest {
    @Test
    fun `mapped spellings`() {
        assertEquals(50.0, Power.kilowatts("50 kW")!!, 0.0)
        assertEquals(3.6, Power.kilowatts("3.6kW")!!, 0.0)
        assertEquals(22.0, Power.kilowatts("22 kW;11 kW")!!, 0.0)
        assertEquals(7.4, Power.kilowatts("7,4 kW")!!, 1e-9)
        assertEquals(11.0, Power.kilowatts("11000 W")!!, 0.0)
        assertEquals(150.0, Power.kilowatts("150")!!, 0.0)
        assertEquals(22.0, Power.kilowatts("22000")!!, 0.0)
        assertEquals(1000.0, Power.kilowatts("1 MW")!!, 0.0)
    }

    @Test
    fun `unreadable values are null`() {
        assertNull(Power.kilowatts(null))
        assertNull(Power.kilowatts(""))
        assertNull(Power.kilowatts("fast"))
    }
}

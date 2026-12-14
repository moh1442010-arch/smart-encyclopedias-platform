package com.mohammedmustafa.almizan.bakery;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Checks ESC/POS raster framing and the common 58/80 mm dot widths. */
@RunWith(AndroidJUnit4.class)
public class ThermalPrinterEncoderTest {
    @Test public void emitsRasterCommandsForBothCommonPaperWidths() {
        byte[] small=ThermalPrinterService.encode("المحاسب الميزان\\nاختبار طباعة 58 مم",58);
        byte[] wide=ThermalPrinterService.encode("المحاسب الميزان\\nاختبار طباعة 80 مم",80);
        assertArrayEquals(new byte[]{0x1B,0x40,0x1B,0x61,0x01,0x1D,0x76,0x30,0x00},
            java.util.Arrays.copyOfRange(small,0,9));
        assertEquals(48,small[9]&0xFF);assertEquals(0,small[10]&0xFF);
        assertEquals(72,wide[9]&0xFF);assertEquals(0,wide[10]&0xFF);
        int smallHeight=(small[11]&0xFF)|((small[12]&0xFF)<<8);
        int wideHeight=(wide[11]&0xFF)|((wide[12]&0xFF)<<8);
        assertTrue(smallHeight>0&&smallHeight<24000);
        assertTrue(wideHeight>0&&wideHeight<24000);
        assertEquals(13+48*smallHeight+6,small.length);
        assertEquals(13+72*wideHeight+6,wide.length);
        assertArrayEquals(new byte[]{0x1B,0x64,0x03,0x1D,0x56,0x01},
            java.util.Arrays.copyOfRange(small,small.length-6,small.length));
    }
}

package com.mohammedmustafa.almizan.bakery;

import org.junit.Test;
import static org.junit.Assert.*;

public class BakeryStockRowsTest {
    @Test public void changingFlourQuantityPreservesConsumptionAndUnitPrice() {
        String rows="دقيق | 50 جوال | 1 | 60000\nخميرة | 20 باكو | 2 | 3000";
        assertEquals("دقيق | 42 جوال | 1 | 60000\nخميرة | 20 باكو | 2 | 3000",
            BakeryStockRows.setFlourQuantity(rows,42));
    }

    @Test public void changingFlourQuantityPreservesAdditionalColumns() {
        assertEquals("flour | 7 bags | 1 | 250 | lot-A",
            BakeryStockRows.setFlourQuantity("flour | 9 bags | 1 | 250 | lot-A",7));
    }

    @Test public void missingFlourRowIsAddedUsingFourColumnSchema() {
        assertEquals("ملح | 10 كيلو | 0 | 200\nدقيق | 5 جوال | 0 | 0",
            BakeryStockRows.setFlourQuantity("ملح | 10 كيلو | 0 | 200",5));
    }

    @Test(expected=IllegalArgumentException.class)
    public void negativeFlourQuantityIsRejected() {
        BakeryStockRows.setFlourQuantity("دقيق | 5 جوال | 1 | 100", -1);
    }

    @Test public void emptyInputCreatesValidFourColumnFlourRow() {
        assertEquals("دقيق | 0 جوال | 0 | 0",BakeryStockRows.setFlourQuantity("",0));
    }
}

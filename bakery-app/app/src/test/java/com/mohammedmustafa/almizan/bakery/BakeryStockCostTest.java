package com.mohammedmustafa.almizan.bakery;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class BakeryStockCostTest {
    @Test public void legacyWholeMajorUnitCostConvertsToCurrencyMinorUnits() {
        assertEquals(60000L, BakeryStockCost.majorToMinor(60000L,0));
        assertEquals(12500L, BakeryStockCost.majorToMinor(125L,2));
    }

    @Test public void weightedAverageUsesOneConsistentMinorUnitScale() {
        // 10 units at 1,000 minor + 10 units at 1,500 minor = 1,250 minor per unit.
        assertEquals(1250L, BakeryStockCost.weightedAverage(10,1000,10,1500));
    }

    @Test public void weightedAverageKeepsExistingStockCostInBaseCurrencyMinorUnits() {
        // Existing 5 units at 60,000 SDG; receive 5 at 80,000 SDG.
        assertEquals(70000L, BakeryStockCost.weightedAverage(5,60000,5,80000));
    }

    @Test public void unchangedManualPricePreservesPreciseImportedUnitCost() throws Exception {
        JSONObject previous=new JSONObject();
        previous.put("items_rows","دقيق | 10 جوال | 1 | 125");
        JSONObject costs=new JSONObject();costs.put("دقيق",12550L);previous.put("unit_cost_minor",costs);
        JSONObject next=BakeryStockCost.reconcileEditedPrices(previous,"دقيق | 9 جوال | 1 | 125",2);
        assertEquals(12550L,next.getLong("دقيق"));
    }

    @Test public void manuallyChangedPriceReplacesPreciseUnitCost() throws Exception {
        JSONObject previous=new JSONObject();
        previous.put("items_rows","دقيق | 10 جوال | 1 | 125");
        JSONObject costs=new JSONObject();costs.put("دقيق",12550L);previous.put("unit_cost_minor",costs);
        JSONObject next=BakeryStockCost.reconcileEditedPrices(previous,"دقيق | 9 جوال | 1 | 130",2);
        assertEquals(13000L,next.getLong("دقيق"));
    }

    @Test(expected=IllegalArgumentException.class)
    public void rejectsNegativeUnitCost() {
        BakeryStockCost.weightedAverage(1,1000,1,-1);
    }
    @Test public void decimalUnitPriceIsDisplayedAndParsedAtCurrencyPrecision() throws Exception {
        assertEquals("125.5",BakeryStockCost.formatMajor(12550L,2));
        JSONObject previous=new JSONObject();
        previous.put("items_rows","دقيق | 10 جوال | 1 | 125.5");
        JSONObject costs=new JSONObject();costs.put("دقيق",12550L);previous.put("unit_cost_minor",costs);
        JSONObject changed=BakeryStockCost.reconcileEditedPrices(previous,"دقيق | 9 جوال | 1 | 130.25",2);
        assertEquals(13025L,changed.getLong("دقيق"));
    }

}

package com.mohammedmustafa.almizan.bakery;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class BakerySalesLedgerTest {
    @Test public void combinesWindowAndDistributionAsOneDailySale() throws Exception {
        JSONObject w=new JSONObject();w.put("cash","1000");w.put("debt","200");w.put("bank","300");w.put("bank_ref","W-1");
        JSONObject d=new JSONObject();d.put("rows","عميل أ | 10 | 400 | 500 | D-1 | 100 | 20 | 7");
        BakerySalesLedger.Totals t=BakerySalesLedger.summarize(w,d);
        assertEquals(1400L,t.cash);assertEquals(800L,t.bank);assertEquals(300L,t.receivable);assertEquals(2500L,t.revenue);
    }
    @Test public void parsesArabicAndPersianDigits() throws Exception {
        JSONObject w=new JSONObject();w.put("cash","١٬٢٥٠");w.put("debt","۲۰۰");
        BakerySalesLedger.Totals t=BakerySalesLedger.summarize(w,new JSONObject());
        assertEquals(1250L,t.cash);assertEquals(200L,t.receivable);assertEquals(1450L,t.revenue);
    }
    @Test public void legacyWindowBankAmountDoesNotBlockExistingRecords() throws Exception {
        JSONObject w=new JSONObject();w.put("bank","450");
        BakerySalesLedger.Totals t=BakerySalesLedger.summarize(w,new JSONObject());
        assertEquals(450L,t.bank);assertEquals(450L,t.revenue);
    }
    @Test public void transferRowsReplaceWindowBankField() throws Exception {
        JSONObject w=new JSONObject();w.put("bank","999");w.put("bank_transfers","100|TX-1\n250|TX-2");
        BakerySalesLedger.Totals t=BakerySalesLedger.summarize(w,new JSONObject());assertEquals(350L,t.bank);assertEquals(350L,t.revenue);
    }
    @Test public void supportsLegacyDistributionRows() {
        assertArrayEquals(new long[]{10,30,20},BakerySalesLedger.distributionTotals("عميل | 1 | 10 | 20 | 30 | 0"));
        assertArrayEquals(new long[]{10,0,20},BakerySalesLedger.distributionTotals("عميل | 1 | 10 | 20 | 0"));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsNegativeDistributionAmount(){BakerySalesLedger.distributionTotals("عميل | 1 | -10 | 0 | TX-1 | 0 | 0 | 7");}
    @Test(expected=IllegalArgumentException.class) public void rejectsNegativeDistributionQuantity() {
        BakerySalesLedger.distributionTotals("عميل | -1 | 10 | 0 |  | 0 | 0 | 7");
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsNegativeDistributionPriceDifference() {
        BakerySalesLedger.distributionTotals("عميل | 1 | 10 | 0 |  | 0 | -1 | 7");
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsBankTransferWithoutReference() throws Exception {JSONObject w=new JSONObject();w.put("bank_transfers","200|");BakerySalesLedger.summarize(w,new JSONObject());}
    @Test public void scalesWholeCurrencyAmountsToMinorUnits() {
        assertEquals(12500L,BakerySalesLedger.toMinorUnits(125,2));
        assertEquals(125000L,BakerySalesLedger.toMinorUnits(125,3));
        assertEquals(125L,BakerySalesLedger.toMinorUnits(125,0));
    }
    @Test(expected=ArithmeticException.class) public void rejectsMinorUnitOverflow() {
        BakerySalesLedger.toMinorUnits(Long.MAX_VALUE,2);
    }
    @Test public void duplicateAggregateIsRecognized() {assertTrue(new BakerySalesLedger.Totals(1,2,3).same(new BakerySalesLedger.Totals(1,2,3)));assertFalse(new BakerySalesLedger.Totals(1,2,3).same(new BakerySalesLedger.Totals(1,2,4)));}
}

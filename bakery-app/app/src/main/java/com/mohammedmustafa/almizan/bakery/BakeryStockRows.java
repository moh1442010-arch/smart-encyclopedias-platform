package com.mohammedmustafa.almizan.bakery;

/**
 * Pure row transformation for the bakery stock editor.
 * Updating flour balance must never discard consumption-rate or unit-price columns.
 */
final class BakeryStockRows {
    private BakeryStockRows() {}

    static String setFlourQuantity(String raw,long quantity) {
        if(quantity<0) throw new IllegalArgumentException("Flour quantity cannot be negative");
        String normalized=raw==null?"":raw.replace("\r\n","\n").replace('\r','\n');
        StringBuilder out=new StringBuilder();
        boolean found=false;
        for(String line:normalized.split("\n",-1)) {
            if(line.trim().isEmpty()) continue;
            String[] columns=line.split("\\|",-1);
            if(columns.length>=3 && isFlour(columns[0].trim())) {
                String[] oldParts=columns[1].trim().split("\\s+",2);
                String unit=oldParts.length>1?oldParts[1]:"جوال";
                for(int i=0;i<columns.length;i++) columns[i]=columns[i].trim();
                columns[1]=quantity+" "+unit;
                line=String.join(" | ",columns);
                found=true;
            }
            if(out.length()>0) out.append('\n');
            out.append(line);
        }
        if(!found) {
            if(out.length()>0) out.append('\n');
            out.append("دقيق | ").append(quantity).append(" جوال | 0 | 0");
        }
        return out.toString();
    }

    private static boolean isFlour(String name) {
        return name.contains("دقيق") || "flour".equalsIgnoreCase(name);
    }
}

package clinicconnect.model;

/** Medicine stock record. The status is derived from the stock count. */
public class Medicine {
    public static final int LOW_STOCK_LIMIT = 10;

    private String name;
    private int stock;

    public Medicine(String name, int stock) { this.name = name; this.stock = stock; }
    public String getName() { return name; }
    public void setName(String n) { name = n; }
    public int getStock() { return stock; }
    public void setStock(int s) { stock = s; }

    public String getStatus() {
        if (stock <= 0) return "Out of Stock";
        if (stock <= LOW_STOCK_LIMIT) return "Low Stock";
        return "Available";
    }
}

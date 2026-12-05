package org.illustro.pixelprofile.sales;
import java.util.UUID;
public class SalesManager {
    public void record(String key, UUID player, String name, long quantity, double total) {}
    public void invalidateTop(String key) {}
}

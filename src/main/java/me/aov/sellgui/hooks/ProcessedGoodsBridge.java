package me.aov.sellgui.hooks;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
public final class ProcessedGoodsBridge {
 private ProcessedGoodsBridge(){}
 public static double price(ItemStack stack){
  if(stack==null||stack.getType().isAir())return 0;
  Plugin p=Bukkit.getPluginManager().getPlugin("BMSProcessedGoods");if(p==null||!p.isEnabled())return 0;
  try{double value=((Number)p.getClass().getMethod("unitPrice",ItemStack.class).invoke(p,stack)).doubleValue();return Double.isFinite(value)&&value>0?value:0;}
  catch(ReflectiveOperationException e){throw new IllegalStateException("Processed goods price bridge failed",e);}
 }
}

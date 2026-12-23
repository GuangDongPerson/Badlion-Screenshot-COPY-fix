package org.objectweb.asm;

/**
 * Bootstrap-visible target for the bytecode injected into Badlion's Wrapper class.
 *
 * <p>The client's child-first class loader delegates {@code org.objectweb.asm.*} to the bootstrap
 * loader. Keeping this one small entry point in that package lets the hook resolve without loading
 * any plugin class through the game's isolated loader.
 */
public final class XelunScreenshotHook {
   private XelunScreenshotHook() {
   }

   public static boolean copyFromFile(String path) {
      try {
         return com.xelun.badlioncopy.ClipboardCopy.copy(path);
      } catch (Throwable error) {
         try {
            com.xelun.badlioncopy.PluginLog.error("hook failed", error);
         } catch (Throwable ignored) {
            // The original Badlion path remains available if the hook cannot report its failure.
         }
         return false;
      }
   }

   /**
    * Replacement for Badlion's native copyImage call. XP expects a JSON object with a boolean
    * success field, so both outcomes are returned immediately and never fall through to gRPC.
    */
   public static String copyFromImagePath(String path) {
      boolean copied;
      try {
         copied = com.xelun.badlioncopy.ClipboardCopy.copyArgument(path);
      } catch (Throwable error) {
         try {
            com.xelun.badlioncopy.PluginLog.error("hook failed", error);
         } catch (Throwable ignored) {
            // Still return a valid failure response to Badlion's UI.
         }
         copied = false;
      }
      return copied ? "{\"success\":true}" : "{\"success\":false}";
   }
}

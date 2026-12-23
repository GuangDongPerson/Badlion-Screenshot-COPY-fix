package com.xelun.badlioncopy;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Locates Java call sites of Wrapper.copyImage. Wrapper.copyImage itself is a native method, so
 * the call site is the earliest bytecode boundary that can be safely intercepted without touching
 * Badlion's native DLL.
 */
final class CallerTransformer {
   private static final String INTERFACE = "net/badlion/a/dh";
   private static final String METHOD = "copyImage";
   private static final String DESCRIPTOR = "(Ljava/lang/String;)Ljava/lang/String;";
   private static final String HOOK_OWNER = "org/objectweb/asm/XelunScreenshotHook";
   private static final String HOOK_NAME = "copyFromImagePath";
   private static final String HOOK_DESCRIPTOR = "(Ljava/lang/String;)Ljava/lang/String;";
   private static final String MARKER = "XelunScreenshotHook";

   private CallerTransformer() {
   }

   static void warmUp() {
      // Loading transformer helpers from inside a ClassFileLoadHook causes JVM circularity errors.
      // Resolve the ASM classes once from runNative, before the payload arms its hook.
      Class<?>[] types = {
         ClassReader.class, ClassVisitor.class, MethodVisitor.class, Opcodes.class
      };
      String[] inner = {"$1", "$2", "$2$1"};
      for (int i = 0; i < inner.length; i++) {
         try {
            Class.forName(CallerTransformer.class.getName() + inner[i], false, null);
         } catch (Throwable error) {
            PluginLog.error("cannot preload transformer class " + inner[i], error);
         }
      }
      PluginLog.info("caller transformer ready (" + types.length + " ASM types)");
   }

   static byte[] transform(String className, byte[] classBytes) {
      if (contains(classBytes, MARKER)) {
         PluginLog.info(className + " already carries the screenshot hook");
         return null;
      }
      ClassReader reader = new ClassReader(classBytes);
      ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_FRAMES) {
         @Override
         protected String getCommonSuperClass(String type1, String type2) {
            try {
               return super.getCommonSuperClass(type1, type2);
            } catch (Throwable error) {
               return "java/lang/Object";
            }
         }
      };
      final String[] callSite = new String[1];
      reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
         @Override
         public MethodVisitor visitMethod(int access, final String name, final String descriptor,
               String signature, String[] exceptions) {
            return new MethodVisitor(Opcodes.ASM9, super.visitMethod(
                  access, name, descriptor, signature, exceptions)) {
               @Override
               public void visitMethodInsn(int opcode, String owner, String calledName,
                     String calledDescriptor, boolean isInterface) {
                  if (opcode == Opcodes.INVOKEINTERFACE && INTERFACE.equals(owner)
                        && METHOD.equals(calledName)
                        && DESCRIPTOR.equals(calledDescriptor)) {
                     // Stack here is [wrapper receiver, JSON argument]. Remove the receiver and
                     // replace Badlion's native gRPC call with the in-JVM clipboard operation.
                     super.visitInsn(Opcodes.SWAP);
                     super.visitInsn(Opcodes.POP);
                     super.visitMethodInsn(Opcodes.INVOKESTATIC, HOOK_OWNER, HOOK_NAME,
                        HOOK_DESCRIPTOR, false);
                     callSite[0] = name + descriptor + " -> " + owner + "." + calledName
                        + calledDescriptor;
                     return;
                  }
                  super.visitMethodInsn(opcode, owner, calledName, calledDescriptor, isInterface);
               }
            };
         }
      }, 0);

      if (callSite[0] == null) {
         return null;
      }
      byte[] patched = writer.toByteArray();
      PluginLog.info("hooked " + className + ": " + callSite[0] + " (" + classBytes.length + " -> "
         + patched.length + " bytes)");
      return patched;
   }

   private static boolean contains(byte[] haystack, String marker) {
      byte[] needle = marker.getBytes(java.nio.charset.StandardCharsets.UTF_8);
      outer:
      for (int i = 0; i <= haystack.length - needle.length; i++) {
         for (int j = 0; j < needle.length; j++) {
            if (haystack[i + j] != needle[j]) {
               continue outer;
            }
         }
         return true;
      }
      return false;
   }
}

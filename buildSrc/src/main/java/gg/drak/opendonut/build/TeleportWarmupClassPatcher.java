package gg.drak.opendonut.build;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Redirects cross-server countdown entry points to {@code CrossServerTeleportWarmup}.
 */
public final class TeleportWarmupClassPatcher {
   private static final Map<String, Redirect> REDIRECTS = Map.of(
      "skido/oOo0oOoOK.class",
      new Redirect(
         "startCountdownThenTransfer",
         "(Lorg/bukkit/entity/Player;Ljava/lang/String;Ljava/lang/String;DDDFF)V",
         "gg/drak/opendonut/teleport/CrossServerTeleportWarmup",
         "startTpaTransfer",
         "(Lskido/oOo0oOoOK;Lorg/bukkit/entity/Player;Ljava/lang/String;Ljava/lang/String;DDDFF)V"
      ),
      "skido/o0o0o0K.class",
      new Redirect(
         "runCountdownThenTransfer",
         "(Lorg/bukkit/entity/Player;Ljava/lang/String;Lskido/o0KoOoOKoOK;)V",
         "gg/drak/opendonut/teleport/CrossServerTeleportWarmup",
         "startSpawnTransfer",
         "(Lskido/o0o0o0K;Lorg/bukkit/entity/Player;Ljava/lang/String;Lskido/o0KoOoOKoOK;)V"
      )
   );

   private TeleportWarmupClassPatcher() {
   }

   public static Set<String> targetEntries() {
      return REDIRECTS.keySet();
   }

   public static byte[] maybePatch(String entryName, byte[] classBytes) {
      Redirect redirect = REDIRECTS.get(entryName);
      return redirect == null ? classBytes : patchClass(classBytes, redirect);
   }

   public static void main(String[] args) throws IOException {
      if (args.length != 2) {
         throw new IllegalArgumentException("Usage: TeleportWarmupClassPatcher <input-jar> <output-jar>");
      }
      patchJar(Path.of(args[0]), Path.of(args[1]));
   }

   public static void patchJar(Path inputJar, Path outputJar) throws IOException {
      Files.createDirectories(outputJar.getParent());
      try (ZipFile zip = new ZipFile(inputJar.toFile());
           ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(outputJar))) {
         var entries = zip.entries();
         while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            out.putNextEntry(new ZipEntry(entry.getName()));
            try (InputStream in = zip.getInputStream(entry)) {
               if (REDIRECTS.containsKey(entry.getName())) {
                  out.write(maybePatch(entry.getName(), in.readAllBytes()));
               } else {
                  in.transferTo(out);
               }
            }
            out.closeEntry();
         }
      }
   }

   private static byte[] patchClass(byte[] classBytes, Redirect redirect) {
      ClassReader reader = new ClassReader(classBytes);
      ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
      reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
         @Override
         public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            if (!name.equals(redirect.methodName) || !descriptor.equals(redirect.methodDesc)) {
               return super.visitMethod(access, name, descriptor, signature, exceptions);
            }

            MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
            mv.visitCode();
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            Type[] args = Type.getArgumentTypes(descriptor);
            int slot = 1;
            for (Type arg : args) {
               mv.visitVarInsn(arg.getOpcode(Opcodes.ILOAD), slot);
               slot += arg.getSize();
            }
            mv.visitMethodInsn(
               Opcodes.INVOKESTATIC,
               redirect.targetOwner,
               redirect.targetName,
               redirect.targetDesc,
               false
            );
            mv.visitInsn(Opcodes.RETURN);
            mv.visitMaxs(0, 0);
            mv.visitEnd();
            return null;
         }
      }, 0);
      return writer.toByteArray();
   }

   private record Redirect(
      String methodName,
      String methodDesc,
      String targetOwner,
      String targetName,
      String targetDesc
   ) {
   }
}

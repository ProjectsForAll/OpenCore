package gg.drak.opendonut.build;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Applies all runtime-jar ASM patches in a single zip pass.
 */
public final class RuntimeJarPatcher {
   private RuntimeJarPatcher() {
   }

   public static void patchJar(Path inputJar, Path outputJar) throws IOException {
      Set<String> targets = new HashSet<>();
      targets.addAll(TeleportWarmupClassPatcher.targetEntries());
      targets.addAll(WorthClassPatcher.targetEntries());
      targets.addAll(BillfordClassPatcher.targetEntries());
      targets.addAll(RtpClassPatcher.targetEntries());

      Files.createDirectories(outputJar.getParent());
      try (ZipFile zip = new ZipFile(inputJar.toFile());
           ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(outputJar))) {
         // Intermediate build artifact — skip compression to cut patch time roughly in half.
         out.setLevel(Deflater.NO_COMPRESSION);
         var entries = zip.entries();
         while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            out.putNextEntry(new ZipEntry(entry.getName()));
            try (InputStream in = zip.getInputStream(entry)) {
               if (targets.contains(entry.getName())) {
                  byte[] bytes = in.readAllBytes();
                  bytes = TeleportWarmupClassPatcher.maybePatch(entry.getName(), bytes);
                  bytes = WorthClassPatcher.maybePatch(entry.getName(), bytes);
                  bytes = BillfordClassPatcher.maybePatch(entry.getName(), bytes);
                  bytes = RtpClassPatcher.maybePatch(entry.getName(), bytes);
                  out.write(bytes);
               } else {
                  in.transferTo(out);
               }
            }
            out.closeEntry();
         }
      }
   }
}

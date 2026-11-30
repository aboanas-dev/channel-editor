package chanedit;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/** Command-line driver to inspect and edit real receiver files with the core library. */
public final class Cli {
    public static void main(String[] args) throws Exception {
        String cmd = args.length > 0 ? args[0] : "info";
        String path = args[1];
        byte[] data = Files.readAllBytes(Paths.get(path));

        if ("roundtrip".equals(cmd)) {
            Editor ed = Editor.open(data);
            byte[] out = ed.save();
            System.out.println("format: " + ed.getFormatName());
            System.out.println("byte-identical: " + java.util.Arrays.equals(data, out)
                    + " (in " + data.length + ", out " + out.length + ")");
            return;
        }

        Editor ed = Editor.open(data);
        System.out.println("format: " + ed.getFormatName());
        System.out.println("channels: " + ed.channelCount());
        List<Editor.ChannelView> chans = ed.channels();

        if ("info".equals(cmd)) {
            int show = args.length > 2 ? Integer.parseInt(args[2]) : 30;
            int tests = 0, scrambled = 0, arabic = 0, arabizable = 0;
            for (Editor.ChannelView c : chans) {
                if (Cleanup.looksLikeTestChannel(c.getName())) tests++;
                if (c.isScrambled()) scrambled++;
                Arabizer.Result r = Arabizer.arabize(c.getName());
                if (hasArabic(c.getName())) arabic++;
                else if (r.method == Arabizer.Method.DICTIONARY) arabizable++;
            }
            System.out.println("test-like: " + tests + ", scrambled: " + scrambled
                    + ", already arabic: " + arabic + ", dictionary-arabizable: " + arabizable);
            for (int i = 0; i < Math.min(show, chans.size()); i++) {
                Editor.ChannelView c = chans.get(i);
                System.out.println((i + 1) + "\t" + c.getKind() + "\t"
                        + (c.isScrambled() ? "$ " : "  ") + c.getName());
            }
            return;
        }

        if ("edit".equals(cmd)) {
            String outPath = args[2];
            int removed = ed.deleteTestChannels();
            int arabized = ed.arabizeNames();
            Files.write(Paths.get(outPath), ed.save());
            System.out.println("removed test channels: " + removed);
            System.out.println("arabized: " + arabized);
            System.out.println("wrote: " + outPath);
            // re-open and show a sample
            Editor ed2 = Editor.open(Files.readAllBytes(Paths.get(outPath)));
            List<Editor.ChannelView> c2 = ed2.channels();
            for (int i = 0; i < Math.min(20, c2.size()); i++) {
                System.out.println((i + 1) + "\t" + c2.get(i).getName());
            }
        }
    }

    private static boolean hasArabic(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 0x0600 && s.charAt(i) <= 0x06FF) return true;
        }
        return false;
    }
}

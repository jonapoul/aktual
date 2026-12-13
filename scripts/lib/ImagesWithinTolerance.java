import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import javax.imageio.ImageIO;

/**
 * Reads relative PNG paths from stdin, one per line, and prints those whose image in the first dir
 * has no colour channel differing from the one in the second dir by more than the tolerance.
 * Anti-aliasing can shift a few channel values between renders, which shouldn't count as a change.
 *
 * Usage: java ImagesWithinTolerance.java <dir a> <dir b> <tolerance> < paths
 */
public class ImagesWithinTolerance {
  public static void main(String[] args) throws Exception {
    File a = new File(args[0]);
    File b = new File(args[1]);
    int tolerance = Integer.parseInt(args[2]);
    BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
    String path;
    while ((path = in.readLine()) != null) {
      if (path.isEmpty()) continue;
      BufferedImage x = ImageIO.read(new File(a, path));
      BufferedImage y = ImageIO.read(new File(b, path));
      if (isWithinTolerance(x, y, tolerance)) System.out.println(path);
    }
  }

  private static boolean isWithinTolerance(BufferedImage a, BufferedImage b, int tolerance) {
    if (a == null || b == null || a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) {
      return false;
    }
    for (int y = 0; y < a.getHeight(); y++) {
      for (int x = 0; x < a.getWidth(); x++) {
        int p = a.getRGB(x, y);
        int q = b.getRGB(x, y);
        for (int shift = 0; shift <= 24; shift += 8) {
          if (Math.abs((p >> shift & 0xFF) - (q >> shift & 0xFF)) > tolerance) return false;
        }
      }
    }
    return true;
  }
}

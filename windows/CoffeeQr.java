import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.QRCodeWriter;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

// Build-time only. Compare the complete payment string, including its original CRC.
class CoffeeQr {
    public static void main(String[] args) throws Exception {
        String expected = "00020101021138530010A000000727012300069704220109"
                + args[0] + "0208QRIBFTTA53037045802VN6304021d";
        if (args[1].equals("render")) {
            var qr = new QRCodeWriter().encode(expected, BarcodeFormat.QR_CODE, 256, 256);
            var img = new BufferedImage(256,256,BufferedImage.TYPE_INT_RGB);
            for (int y=0;y<256;y++) for (int x=0;x<256;x++)
                img.setRGB(x,y,qr.get(x,y)?0:0xffffff);
            ImageIO.write(img,"png",new File(args[2]));
        }
        var image=ImageIO.read(new File(args[2]));
        int w=image.getWidth(), h=image.getHeight();
        var source=new RGBLuminanceSource(w,h,image.getRGB(0,0,w,h,null,0,w));
        var result=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source)));
        if (!expected.equals(result.getText())) throw new IllegalStateException("VietQR mismatch");
        System.out.println("VietQR OK");
    }
}

package pe.tambo.inventario.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.oned.Code128Writer;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import pe.tambo.inventario.dao.MovimientoRepository;
import pe.tambo.inventario.model.Movimiento;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

@Service
public class MovimientoPdfService {
    private final MovimientoRepository movimientos;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public MovimientoPdfService(MovimientoRepository movimientos) { this.movimientos = movimientos; }

    public byte[] generarPdf(Long id) {
        Movimiento m = movimientos.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Movimiento no encontrado."));
        String codigoBarras = "MOV-" + m.getId();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 45, 45, 45, 45);
            PdfWriter.getInstance(document, out);
            document.open();

            Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20);
            Font subtitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
            Font normal = FontFactory.getFont(FontFactory.HELVETICA, 11);

            Paragraph encabezado = new Paragraph("TAMBO - COMPROBANTE DE MOVIMIENTO", titulo);
            encabezado.setAlignment(Element.ALIGN_CENTER);
            document.add(encabezado);
            document.add(new Paragraph("Código de movimiento: " + codigoBarras, subtitulo));
            document.add(new Paragraph("Fecha: " + m.getFecha().format(FECHA), normal));
            document.add(Chunk.NEWLINE);

            Table tabla = new Table(2);
            tabla.setWidth(100);
            tabla.setPadding(8);
            agregarFila(tabla, "Producto", m.getProducto().getNombre(), subtitulo, normal);
            agregarFila(tabla, "Código producto", m.getProducto().getCodigo(), subtitulo, normal);
            agregarFila(tabla, "Tipo de movimiento", m.getTipo(), subtitulo, normal);
            agregarFila(tabla, "Cantidad", String.valueOf(m.getCantidad()), subtitulo, normal);
            agregarFila(tabla, "Motivo", m.getMotivo(), subtitulo, normal);
            agregarFila(tabla, "Ubicación / destino", m.getUbicacion(), subtitulo, normal);
            agregarFila(tabla, "Usuario responsable", m.getUsuario(), subtitulo, normal);
            document.add(tabla);
            document.add(Chunk.NEWLINE);

            Paragraph bcTitle = new Paragraph("Código de barras del movimiento", subtitulo);
            bcTitle.setAlignment(Element.ALIGN_CENTER);
            document.add(bcTitle);
            byte[] barcode = generarBarcode(codigoBarras);
            Image barcodeImage = Image.getInstance(barcode);
            barcodeImage.scaleToFit(360, 100);
            barcodeImage.setAlignment(Element.ALIGN_CENTER);
            document.add(barcodeImage);
            Paragraph bcText = new Paragraph(codigoBarras, normal);
            bcText.setAlignment(Element.ALIGN_CENTER);
            document.add(bcText);
            document.add(Chunk.NEWLINE);
            Paragraph pie = new Paragraph("Documento generado automáticamente por el Sistema de Inventario Tambo.", normal);
            pie.setAlignment(Element.ALIGN_CENTER);
            document.add(pie);
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo generar el PDF del movimiento.", e);
        }
    }

    private void agregarFila(Table tabla, String etiqueta, String valor, Font bold, Font normal) {
        tabla.addCell(new Phrase(etiqueta, bold));
        tabla.addCell(new Phrase(valor == null || valor.isBlank() ? "No especificado" : valor, normal));
    }

    private byte[] generarBarcode(String texto) throws Exception {
        Code128Writer writer = new Code128Writer();
        BitMatrix matrix = writer.encode(texto, BarcodeFormat.CODE_128, 500, 120);
        BufferedImage image = MatrixToImageWriter.toBufferedImage(matrix);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "PNG", out);
        return out.toByteArray();
    }
}

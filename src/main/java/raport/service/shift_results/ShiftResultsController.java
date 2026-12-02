package raport.service.shift_results;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import raport.model.ShiftResultsData;
import raport.service.pdf.GeneratedFile;
import raport.service.pdf.PdfReportFacade;
import raport.service.pdf.PdfResponses;

import java.io.IOException;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ShiftResultsController {

    private final ShiftResultsService generatorService;
    private final PdfReportFacade pdfReportFacade;

    @PostMapping("/shift-results")
    public ResponseEntity<String> create(@RequestBody ShiftResultsData request) {
        try {
            String filePath = generatorService.generateAndSaveReport(request);
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body("Рапорт успешно сформирован. Путь к файлу: " + filePath);
        } catch (IOException e) {
            return ResponseEntity.internalServerError()
                    .body("Ошибка при генерации рапорта: " + e.getMessage());
        }
    }

    @PostMapping("/shift-results/pdf")
    public ResponseEntity<byte[]> createPdf(@RequestBody ShiftResultsData request) {
        try {
            GeneratedFile pdf = pdfReportFacade.createShiftResultsPdf(request);
            return PdfResponses.inline(pdf);
        } catch (IOException e) {
            return ResponseEntity.internalServerError()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(("Ошибка при генерации рапорта: " + e.getMessage()).getBytes());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ResponseEntity.internalServerError()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body("Ошибка при генерации рапорта: interrupted".getBytes());
        }
    }
}

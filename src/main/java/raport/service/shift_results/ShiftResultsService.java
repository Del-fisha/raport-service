package raport.service.shift_results;

import com.deepoove.poi.XWPFTemplate;
import com.github.aleksandy.petrovich.Case;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import raport.dto.PersonDto;
import raport.model.ShiftResultRouteData;
import raport.model.ShiftResultsData;
import raport.service.DeclensionService;
import raport.service.pdf.DocxPageMerger;
import raport.service.pdf.DocxToPdfConverter;

import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ShiftResultsService {

    private static final String PAIR_TEMPLATE = "templates/on_the_work_down.docx";
    private static final String SINGLE_TEMPLATE = "templates/on_the_work_down_18_8.docx";

    private final DeclensionService declensionService;
    private final DocxToPdfConverter docxToPdfConverter;

    public String generateAndSaveReport(ShiftResultsData data) throws IOException {
        byte[] bytes = renderMerged(data);

        int routes = data.getRoutes() == null ? 0 : data.getRoutes().size();
        String fileName = String.format("Результаты смены %s (%d).docx",
                data.getShiftDate() == null ? "" : data.getShiftDate(),
                routes);

        Path directory = Paths.get("output_reports");
        if (!Files.exists(directory)) {
            Files.createDirectories(directory);
        }
        Path filePath = directory.resolve(fileName);
        try (FileOutputStream fos = new FileOutputStream(filePath.toFile())) {
            fos.write(bytes);
        }

        try {
            docxToPdfConverter.convert(filePath.toAbsolutePath());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while converting DOCX to PDF", e);
        }
        return filePath.toAbsolutePath().toString();
    }

    byte[] renderMerged(ShiftResultsData data) throws IOException {
        List<ShiftResultRouteData> routes = data.getRoutes();
        if (routes == null || routes.isEmpty()) {
            throw new IOException("Не выбраны наряды");
        }

        List<byte[]> pages = new ArrayList<>();
        int index = 0;
        while (index + 1 < routes.size()) {
            pages.add(render(PAIR_TEMPLATE, templateData(data, routes.get(index), routes.get(index + 1))));
            index += 2;
        }
        if (index < routes.size()) {
            pages.add(render(SINGLE_TEMPLATE, templateData(data, routes.get(index), null)));
        }
        return DocxPageMerger.concat(pages);
    }

    private byte[] render(String template, Map<String, String> templateData) throws IOException {
        try (InputStream is = new ClassPathResource(template).getInputStream()) {
            XWPFTemplate compiled = XWPFTemplate.compile(is).render(templateData);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            compiled.write(bos);
            compiled.close();
            return bos.toByteArray();
        }
    }

    private Map<String, String> templateData(ShiftResultsData data, ShiftResultRouteData first, ShiftResultRouteData second) {
        Map<String, String> templateData = new HashMap<>();
        PersonDto recipient = data.getRecipient();
        templateData.put("commanderFullPost",
                declensionService.declineRankOrPosition(recipient == null ? null : recipient.getPosition()));
        templateData.put("commanderRank",
                declensionService.declineRankOrPosition(recipient == null ? null : recipient.getRank()));
        templateData.put("commanderFullName",
                recipient == null ? "" : declensionService.getDeclinedShortName(recipient, Case.DATIVE));
        templateData.put("shiftDate", data.getShiftDate() == null ? "" : data.getShiftDate());

        putRoute(templateData, first, 1);
        if (second != null) {
            putRoute(templateData, second, 2);
        }
        return templateData;
    }

    private void putRoute(Map<String, String> templateData, ShiftResultRouteData route, int suffix) {
        String mark = "_" + suffix;
        templateData.put("numberOfShift" + mark, route == null || route.getNumberOfShift() == null ? "" : route.getNumberOfShift());
        templateData.put("countAdministrativeViolations" + mark, number(route == null ? 0 : route.getCountAdministrativeViolations()));
        templateData.put("count_18_8" + mark, number(route == null ? 0 : route.getCount188()));
        templateData.put("count_19_3" + mark, number(route == null ? 0 : route.getCount193()));
        templateData.put("count_20_1" + mark, number(route == null ? 0 : route.getCount201()));
        templateData.put("count_20_20" + mark, number(route == null ? 0 : route.getCount2020()));
        templateData.put("count_20_21" + mark, number(route == null ? 0 : route.getCount2021()));
        templateData.put("count_20_25" + mark, number(route == null ? 0 : route.getCount2025()));
        templateData.put("countIbdr" + mark, number(route == null ? 0 : route.getCountIbdr()));
        templateData.put("countCrimitalViolations" + mark, number(route == null ? 0 : route.getCountCrimitalViolations()));
        templateData.put("countOfStatements" + mark, number(route == null ? 0 : route.getCountOfStatements()));

        PersonDto employee = route == null ? null : route.getEmployee();
        templateData.put("EmployeeFullPost" + mark, employee == null || employee.getPosition() == null ? "" : employee.getPosition());
        templateData.put("EmployeeRank" + mark, employee == null || employee.getRank() == null ? "" : employee.getRank());
        templateData.put("EmployeeFullName" + mark, employeeName(employee));
    }

    private String employeeName(PersonDto employee) {
        if (employee == null || employee.getLastName() == null || employee.getLastName().isBlank()) {
            return "";
        }
        return declensionService.getDeclinedShortName(employee, Case.NOMINATIVE);
    }

    private static String number(int value) {
        return Integer.toString(value);
    }
}

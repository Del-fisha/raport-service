package raport.service.shift_results;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import raport.dto.PersonDto;
import raport.model.ShiftResultRouteData;
import raport.model.ShiftResultsData;
import raport.service.DeclensionService;
import raport.service.pdf.DocxToPdfConverter;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ShiftResultsPagesTest {

    @Test
    void evenNumberOfRoutesFillsPairPagesWithoutTheSingleTemplate() throws Exception {
        byte[] docx = service().renderMerged(data(List.of(
                route("МП 28", 41, 15, "Иванов"),
                route("МП 30", 42, 17, "Петров"),
                route("СП 3", 44, 21, "Сидоров"),
                route("МП 6", 45, 23, "Орлов")
        )));
        String text = text(docx);

        assertThat(text).contains("МП 28", "МП 30", "СП 3", "МП 6");
        assertThat(text).doesNotContain("правила пребывания");
        assertThat(text).doesNotContain("{{");
        assertThat(text.indexOf("41")).isLessThan(text.indexOf("МП 30"));
        assertThat(text.indexOf("МП 30")).isLessThan(text.indexOf("42"));
        assertThat(text.indexOf("15")).isLessThan(text.indexOf("17"));
        assertThat(text.indexOf("СП 3")).isGreaterThan(text.indexOf("МП 30"));
        assertThat(pageBreaks(docx)).isEqualTo(1);
    }

    @Test
    void oddNumberOfRoutesPutsTheLastRouteOnTheSingleTemplate() throws Exception {
        byte[] docx = service().renderMerged(data(List.of(
                route("МП 28", 41, 15, "Иванов"),
                route("МП 30", 42, 17, "Петров"),
                route("СП 3", 43, 21, "Сидоров")
        )));
        String text = text(docx);

        assertThat(text).contains("МП 28", "МП 30", "СП 3", "Сидоров");
        assertThat(text).contains("правила пребывания");
        assertThat(text).doesNotContain("{{");
        assertThat(text.indexOf("СП 3")).isGreaterThan(text.indexOf("МП 30"));
        assertThat(text.indexOf("43")).isGreaterThan(text.indexOf("СП 3"));
        assertThat(pageBreaks(docx)).isEqualTo(1);
    }

    @Test
    void singleRouteUsesOnlyTheSingleTemplate() throws Exception {
        byte[] docx = service().renderMerged(data(List.of(route("МП 6", 7, 3, "Орлов"))));
        String text = text(docx);

        assertThat(text).contains("МП 6");
        assertThat(text).contains("Орлов");
        assertThat(text).contains("правила пребывания");
        assertThat(text).doesNotContain("{{");
        assertThat(pageBreaks(docx)).isZero();
    }

    private static ShiftResultsService service() {
        DeclensionService declension = mock(DeclensionService.class);
        when(declension.declineRankOrPosition(any())).thenAnswer(invocation -> {
            String value = invocation.getArgument(0);
            return value == null ? "" : value;
        });
        when(declension.getDeclinedShortName(any(), any())).thenAnswer(invocation -> {
            PersonDto person = invocation.getArgument(0);
            return person.getLastName();
        });
        return new ShiftResultsService(declension, mock(DocxToPdfConverter.class));
    }

    private static ShiftResultsData data(List<ShiftResultRouteData> routes) {
        ShiftResultsData data = new ShiftResultsData();
        data.setShiftDate("02.12.2026");
        data.setRecipient(person("Платов", "Начальник", "полковник"));
        data.setRoutes(routes);
        return data;
    }

    private static ShiftResultRouteData route(String number, int article188, int statements, String lastName) {
        ShiftResultRouteData route = new ShiftResultRouteData();
        route.setNumberOfShift(number);
        route.setCount188(article188);
        route.setCountOfStatements(statements);
        route.setEmployee(person(lastName, "Полицейский", "сержант"));
        return route;
    }

    private static PersonDto person(String lastName, String position, String rank) {
        PersonDto person = new PersonDto();
        person.setLastName(lastName);
        person.setFirstName("Иван");
        person.setMiddleName("Иванович");
        person.setPosition(position);
        person.setRank(rank);
        person.setGender("MALE");
        return person;
    }

    private static String text(byte[] docx) throws Exception {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            return document.getParagraphs().stream()
                    .map(paragraph -> paragraph.getText())
                    .reduce("", (left, right) -> left + "\n" + right);
        }
    }

    private static int pageBreaks(byte[] docx) throws Exception {
        String xml = documentXml(docx);
        int count = 0;
        int from = 0;
        String mark = "w:type=\"page\"";
        while (true) {
            int index = xml.indexOf(mark, from);
            if (index < 0) {
                return count;
            }
            count++;
            from = index + mark.length();
        }
    }

    private static String documentXml(byte[] docx) throws Exception {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(docx))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if ("word/document.xml".equals(entry.getName())) {
                    return new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new IllegalStateException("document.xml missing");
    }
}

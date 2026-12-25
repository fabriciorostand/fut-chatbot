package com.chatbot.licita.domains.costsheet;

import com.chatbot.licita.domains.bidding.BiddingDetails;
import com.chatbot.licita.exceptions.InvalidCostSheetException;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CostSheetReaderTest {

    private static final String TEMPLATE = "modelo-planilha-custos.xlsx";
    private static final String LINHARES = "planilha-linhares-ficticia.xlsx";

    private final CostSheetReader reader = new CostSheetReader();

    @ParameterizedTest
    @ValueSource(strings = {TEMPLATE, LINHARES})
    void calculatesTheSameTotalsAsExcel(String file) throws IOException {
        CostSheetEntity costSheet = reader.read(contentOf(file)).costSheet();

        assertThat(List.of(
                costSheet.laborCost(),
                costSheet.otherCosts(),
                costSheet.directCost(),
                costSheet.administrativeCost(),
                costSheet.taxCost(),
                costSheet.profit(),
                costSheet.price()
        )).usingElementComparator(BigDecimal::compareTo).isEqualTo(excelTotalsOf(file));
    }

    @Test
    void calculatesThePriceForEachProfit() throws IOException {
        CostSheetEntity costSheet = reader.read(contentOf(LINHARES)).costSheet();

        assertThat(costSheet.priceWithProfit(new BigDecimal("0.15"))).isEqualByComparingTo("91052.91");
        assertThat(costSheet.priceWithProfit(new BigDecimal("0.07"))).isEqualByComparingTo("82417.19");
        assertThat(costSheet.priceWithProfit(BigDecimal.ZERO)).isEqualByComparingTo("76101.70");
    }

    @Test
    void calculatesTheProfitOfAnyPrice() throws IOException {
        CostSheetEntity costSheet = reader.read(contentOf(LINHARES)).costSheet();

        assertThat(costSheet.profitAt(new BigDecimal("80000"))).isEqualByComparingTo("3561.10");
        assertThat(costSheet.profitAt(new BigDecimal("72571"))).isEqualByComparingTo("-3225.29");
    }

    @Test
    void readsTheBiddingAndTheAssumptions() throws IOException {
        CostSheetFile file = reader.read(contentOf(LINHARES));
        BiddingDetails bidding = file.bidding();
        CostSheetEntity costSheet = file.costSheet();

        assertThat(bidding.agencyName()).isEqualTo("Serviço Autônomo de Água e Esgoto de Linhares-ES");
        assertThat(bidding.agencyCnpj()).isNull();
        assertThat(bidding.modality()).isEqualTo("Pregão Eletrônico");
        assertThat(bidding.number()).isEqualTo("5");
        assertThat(bidding.year()).isEqualTo(2026);
        assertThat(costSheet.getContractMonths()).isEqualTo(36);
        assertThat(costSheet.getCollectiveAgreement()).isEqualTo("Sindpd-SP/Seprosp 2026/2027");
        assertThat(costSheet.getTaxRegime()).isEqualTo("Lucro presumido");
        assertThat(costSheet.getBaseDate()).isEqualTo(LocalDate.of(2026, 1, 1));
    }

    @Test
    void readsOnlyTheFilledRows() throws IOException {
        CostSheetEntity costSheet = reader.read(contentOf(LINHARES)).costSheet();

        assertThat(costSheet.getRoles()).extracting(CostSheetRole::name).containsExactly("Analista de suporte (parcial)");
        assertThat(costSheet.getRoles()).extracting(CostSheetRole::weeklyHours).containsExactly(8);
        assertThat(costSheet.getItems()).extracting(CostSheetItem::recurrence).containsExactly(
                CostRecurrence.MONTHLY,
                CostRecurrence.MONTHLY,
                CostRecurrence.ONE_TIME,
                CostRecurrence.ONE_TIME
        );
        assertThat(costSheet.getTaxes()).extracting(CostSheetTax::name).containsExactly("PIS", "Cofins", "ISS");
    }

    @Test
    void keepsTheEstimatedValueOutOfTheBidding() throws IOException {
        CostSheetFile withValue = reader.read(contentOf(TEMPLATE));
        CostSheetFile confidential = reader.read(contentOf(LINHARES));

        assertThat(withValue.costSheet().getEstimatedValue()).isEqualByComparingTo("240000");
        assertThat(withValue.bidding().estimatedValue()).isNull();
        assertThat(confidential.costSheet().getEstimatedValue()).isNull();
    }

    @Test
    void rejectsFileThatIsNotASpreadsheet() {
        byte[] text = "Planilha em texto puro".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> reader.read(text)).isInstanceOf(InvalidCostSheetException.class);
    }

    @Test
    void rejectsIncompleteFile() throws IOException {
        byte[] incomplete = Arrays.copyOf(contentOf(TEMPLATE), 3000);

        assertThatThrownBy(() -> reader.read(incomplete)).isInstanceOf(InvalidCostSheetException.class);
    }

    @Test
    void rejectsZipThatIsNotASpreadsheet() throws IOException {
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(content)) {
            zip.putNextEntry(new ZipEntry("edital.txt"));
        }

        assertThat(reader.canRead(content.toByteArray())).isTrue();
        assertThatThrownBy(() -> reader.read(content.toByteArray())).isInstanceOf(InvalidCostSheetException.class);
    }

    private List<BigDecimal> excelTotalsOf(String file) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ClassPathResource("evals/files/" + file).getInputStream())) {
            Sheet summary = workbook.getSheet("Resumo");

            return List.of(
                    valueOf(summary, 16),
                    valueOf(summary, 17),
                    valueOf(summary, 18),
                    valueOf(summary, 19),
                    valueOf(summary, 20),
                    valueOf(summary, 21),
                    valueOf(summary, 22)
            );
        }
    }

    private BigDecimal valueOf(Sheet summary, int row) {
        double value = summary.getRow(row - 1).getCell(1).getNumericCellValue();

        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private byte[] contentOf(String file) throws IOException {
        return new ClassPathResource("evals/files/" + file).getContentAsByteArray();
    }

}

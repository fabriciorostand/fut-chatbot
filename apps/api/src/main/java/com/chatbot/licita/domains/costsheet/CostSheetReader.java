package com.chatbot.licita.domains.costsheet;

import com.chatbot.licita.domains.bidding.BiddingDetails;
import com.chatbot.licita.domains.uploadedfile.identification.ExtractedBidding;
import com.chatbot.licita.exceptions.InvalidCostSheetException;
import org.apache.poi.UnsupportedFileFormatException;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.poifs.filesystem.FileMagic;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

@Component
public class CostSheetReader {

    private static final int FIRST_ROLE_ROW = 5;
    private static final int FIRST_ITEM_ROW = 5;
    private static final int FIRST_TAX_ROW = 10;

    public boolean canRead(byte[] content) {
        return FileMagic.valueOf(content) == FileMagic.OOXML;
    }

    public CostSheetFile read(byte[] content) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            return new CostSheetFile(biddingOf(workbook.getSheet("Resumo")), costSheetOf(workbook));
        } catch (IOException | UnsupportedFileFormatException | POIXMLException exception) {
            throw new InvalidCostSheetException("O arquivo não pôde ser lido como planilha", exception);
        }
    }

    private CostSheetEntity costSheetOf(XSSFWorkbook workbook) {
        Sheet summary = workbook.getSheet("Resumo");
        Sheet companyRates = workbook.getSheet("Taxa da empresa");
        Sheet assumptions = workbook.getSheet("Premissas");

        CostSheetEntity costSheet = new CostSheetEntity();
        costSheet.setContractMonths(number(summary, "B11").intValueExact());
        costSheet.setEstimatedValue(isEmpty(summary, "B12") ? null : number(summary, "B12"));
        costSheet.setAdministrativeRate(number(companyRates, "B5"));
        costSheet.setProfitRate(number(companyRates, "B6"));
        costSheet.setCollectiveAgreement(text(assumptions, "B5"));
        costSheet.setTaxRegime(text(assumptions, "B6"));
        costSheet.setBaseDate(date(assumptions, "B7"));
        costSheet.getRoles().addAll(rolesOf(workbook.getSheet("Mão de obra")));
        costSheet.getItems().addAll(itemsOf(workbook.getSheet("Outros custos")));
        costSheet.getTaxes().addAll(taxesOf(companyRates));

        return costSheet;
    }

    private BiddingDetails biddingOf(Sheet summary) {
        ExtractedBidding bidding = new ExtractedBidding(
                text(summary, "B5"),
                text(summary, "B6"),
                text(summary, "B7"),
                text(summary, "B8"),
                text(summary, "B9"),
                null,
                text(summary, "B10"),
                null
        );

        return BiddingDetails.of(bidding, null);
    }

    private List<CostSheetRole> rolesOf(Sheet labor) {
        return rowsOf(labor, FIRST_ROLE_ROW, row -> new CostSheetRole(
                text(labor, "A" + row),
                number(labor, "B" + row).intValueExact(),
                number(labor, "C" + row).intValueExact(),
                number(labor, "D" + row),
                number(labor, "E" + row),
                number(labor, "F" + row),
                number(labor, "G" + row),
                number(labor, "H" + row),
                number(labor, "I" + row)
        ));
    }

    private List<CostSheetItem> itemsOf(Sheet otherCosts) {
        return rowsOf(otherCosts, FIRST_ITEM_ROW, row -> new CostSheetItem(
                text(otherCosts, "A" + row),
                number(otherCosts, "B" + row),
                number(otherCosts, "C" + row),
                CostRecurrence.of(text(otherCosts, "D" + row))
        ));
    }

    private List<CostSheetTax> taxesOf(Sheet companyRates) {
        return rowsOf(companyRates, FIRST_TAX_ROW, row -> new CostSheetTax(
                text(companyRates, "A" + row),
                number(companyRates, "B" + row)
        ));
    }

    private <T> List<T> rowsOf(Sheet sheet, int firstRow, IntFunction<T> reader) {
        return IntStream.rangeClosed(firstRow, sheet.getLastRowNum() + 1)
                .filter(row -> !isEmpty(sheet, "A" + row))
                .mapToObj(reader)
                .toList();
    }

    private String text(Sheet sheet, String address) {
        return new DataFormatter().formatCellValue(cell(sheet, address)).strip();
    }

    private BigDecimal number(Sheet sheet, String address) {
        return isEmpty(sheet, address) ? BigDecimal.ZERO : BigDecimal.valueOf(cell(sheet, address).getNumericCellValue());
    }

    private LocalDate date(Sheet sheet, String address) {
        return isEmpty(sheet, address) ? null : cell(sheet, address).getLocalDateTimeCellValue().toLocalDate();
    }

    private boolean isEmpty(Sheet sheet, String address) {
        Cell cell = cell(sheet, address);

        return cell == null || cell.getCellType() == CellType.BLANK;
    }

    private Cell cell(Sheet sheet, String address) {
        CellReference reference = new CellReference(address);

        return sheet.getRow(reference.getRow()) == null ? null : sheet.getRow(reference.getRow()).getCell(reference.getCol());
    }

}

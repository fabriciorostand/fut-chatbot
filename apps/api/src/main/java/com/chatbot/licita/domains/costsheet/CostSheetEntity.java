package com.chatbot.licita.domains.costsheet;

import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "cost_sheets")
@Getter
@Setter
public class CostSheetEntity {

    @Id
    @UuidGenerator
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_file_id", nullable = false, unique = true)
    private UploadedFileEntity uploadedFile;

    @Column(name = "contract_months", nullable = false)
    private int contractMonths;

    @Column(name = "estimated_value", precision = 15, scale = 2)
    private BigDecimal estimatedValue;

    @Column(name = "administrative_rate", nullable = false, precision = 12, scale = 10)
    private BigDecimal administrativeRate;

    @Column(name = "profit_rate", nullable = false, precision = 12, scale = 10)
    private BigDecimal profitRate;

    @Column(name = "collective_agreement")
    private String collectiveAgreement;

    @Column(name = "tax_regime", length = 60)
    private String taxRegime;

    @Column(name = "base_date")
    private LocalDate baseDate;

    @ElementCollection
    @CollectionTable(name = "cost_sheet_roles", joinColumns = @JoinColumn(name = "cost_sheet_id"))
    @OrderColumn(name = "position")
    private List<CostSheetRole> roles = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "cost_sheet_items", joinColumns = @JoinColumn(name = "cost_sheet_id"))
    @OrderColumn(name = "position")
    private List<CostSheetItem> items = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "cost_sheet_taxes", joinColumns = @JoinColumn(name = "cost_sheet_id"))
    @OrderColumn(name = "position")
    private List<CostSheetTax> taxes = new ArrayList<>();

    public CostSheetEntity withQuantities(Map<String, Integer> quantitiesByRole) {
        List<CostSheetRole> changedRoles = roles.stream()
                .map(role -> role.withQuantity(quantitiesByRole.getOrDefault(role.name(), role.quantity())))
                .toList();
        CostSheetEntity simulated = new CostSheetEntity();
        simulated.setUploadedFile(uploadedFile);
        simulated.setContractMonths(contractMonths);
        simulated.setAdministrativeRate(administrativeRate);
        simulated.setProfitRate(profitRate);
        simulated.setRoles(changedRoles);
        simulated.setItems(List.copyOf(items));
        simulated.setTaxes(List.copyOf(taxes));

        return simulated;
    }

    public BigDecimal laborCost() {
        return roles.stream()
                .map(role -> role.totalCost(contractMonths))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal otherCosts() {
        return items.stream()
                .map(item -> item.totalCost(contractMonths))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal directCost() {
        return laborCost().add(otherCosts());
    }

    public BigDecimal administrativeCost() {
        return directCost()
                .multiply(administrativeRate)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal price() {
        return priceWithProfit(profitRate);
    }

    public BigDecimal priceWithProfit(BigDecimal rate) {
        BigDecimal costs = directCost().add(administrativeCost());
        BigDecimal costsShare = BigDecimal.ONE.subtract(taxRate()).subtract(rate);

        return costs.divide(costsShare, 2, RoundingMode.HALF_UP);
    }

    public BigDecimal taxCost() {
        return taxCostAt(price());
    }

    public BigDecimal profit() {
        return profitAt(price());
    }

    public BigDecimal profitAt(BigDecimal price) {
        return price
                .subtract(directCost())
                .subtract(administrativeCost())
                .subtract(taxCostAt(price));
    }

    private BigDecimal taxCostAt(BigDecimal price) {
        return price
                .multiply(taxRate())
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal taxRate() {
        return taxes.stream()
                .map(CostSheetTax::rate)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

}

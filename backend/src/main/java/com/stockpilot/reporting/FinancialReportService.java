package com.stockpilot.reporting;

import com.stockpilot.invoice.InvoicePaymentRepository;
import com.stockpilot.invoice.InvoiceRepository;
import com.stockpilot.invoice.InvoiceStatus;
import com.stockpilot.invoice.SupplierBillRepository;
import com.stockpilot.invoice.SupplierPaymentRepository;
import com.stockpilot.orders.CustomerReturnRepository;
import com.stockpilot.orders.SalesOrder;
import com.stockpilot.orders.SalesOrderItem;
import com.stockpilot.orders.SalesOrderRepository;
import com.stockpilot.orders.SalesStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FinancialReportService {
    private static final List<SalesStatus> REVENUE_STATUSES =
            List.of(SalesStatus.PARTIALLY_FULFILLED, SalesStatus.FULFILLED, SalesStatus.CANCELLED);
    private static final List<InvoiceStatus> EXCLUDED_INVOICES =
            List.of(InvoiceStatus.DRAFT, InvoiceStatus.CANCELLED);
    private final SalesOrderRepository orders;
    private final CustomerReturnRepository returns;
    private final InvoiceRepository invoices;
    private final InvoicePaymentRepository invoicePayments;
    private final SupplierBillRepository supplierBills;
    private final SupplierPaymentRepository supplierPayments;

    public FinancialReportService(SalesOrderRepository orders, CustomerReturnRepository returns,
                                  InvoiceRepository invoices, InvoicePaymentRepository invoicePayments,
                                  SupplierBillRepository supplierBills, SupplierPaymentRepository supplierPayments) {
        this.orders = orders;
        this.returns = returns;
        this.invoices = invoices;
        this.invoicePayments = invoicePayments;
        this.supplierBills = supplierBills;
        this.supplierPayments = supplierPayments;
    }

    @Transactional(readOnly = true)
    public FinancialSummary summary(boolean includeSupplierFinance) {
        Map<Long, Long> returnedByItem = new HashMap<>();
        returns.findAll().forEach(returned ->
                returnedByItem.merge(returned.getItem().getId(), (long) returned.getQuantity(), Long::sum));
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal refunds = BigDecimal.ZERO;
        for (SalesOrder order : orders.findAllByStatusIn(REVENUE_STATUSES)) {
            if (order.getSubtotal().signum() == 0) continue;
            BigDecimal factor = order.getTotal().divide(order.getSubtotal(), 10, RoundingMode.HALF_UP);
            for (SalesOrderItem item : order.getItems()) {
                long fulfilled = item.getFulfilledQuantity();
                long returned = Math.min(fulfilled, returnedByItem.getOrDefault(item.getId(), 0L));
                gross = gross.add(item.getUnitPrice().multiply(BigDecimal.valueOf(fulfilled)).multiply(factor));
                refunds = refunds.add(item.getUnitPrice().multiply(BigDecimal.valueOf(returned)).multiply(factor));
            }
        }
        BigDecimal revenue = gross.subtract(refunds).setScale(2, RoundingMode.HALF_UP);
        BigDecimal grossSales = gross.setScale(2, RoundingMode.HALF_UP);
        BigDecimal returnTotal = refunds.setScale(2, RoundingMode.HALF_UP);
        BigDecimal customerPayments = invoicePayments.sumAllActive().setScale(2, RoundingMode.HALF_UP);
        BigDecimal billedInvoices = invoices.sumTotalExcludingStatuses(EXCLUDED_INVOICES);
        BigDecimal customerOutstanding = billedInvoices.subtract(customerPayments).max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal taxCollected = invoices.sumTaxPaidExcludingStatuses(EXCLUDED_INVOICES).setScale(2, RoundingMode.HALF_UP);

        BigDecimal expenditure = null;
        BigDecimal paidToSuppliers = null;
        BigDecimal supplierOutstanding = null;
        BigDecimal cashFlow = customerPayments;
        if (includeSupplierFinance) {
            expenditure = supplierBills.sumAllAmounts().setScale(2, RoundingMode.HALF_UP);
            paidToSuppliers = supplierPayments.sumAllActive().setScale(2, RoundingMode.HALF_UP);
            supplierOutstanding = expenditure.subtract(paidToSuppliers).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            cashFlow = customerPayments.subtract(paidToSuppliers).setScale(2, RoundingMode.HALF_UP);
        }
        return new FinancialSummary(grossSales, taxCollected, returnTotal, revenue, customerPayments,
                customerOutstanding, expenditure, paidToSuppliers, supplierOutstanding,
                cashFlow.setScale(2, RoundingMode.HALF_UP));
    }

    public record FinancialSummary(BigDecimal grossSales, BigDecimal salesTaxCollected, BigDecimal returns,
                                   BigDecimal netRevenue, BigDecimal customerPaymentsReceived,
                                   BigDecimal customerOutstanding, BigDecimal purchaseExpenditure,
                                   BigDecimal supplierPaymentsMade, BigDecimal supplierOutstanding,
                                   BigDecimal netCashFlow) {}
}

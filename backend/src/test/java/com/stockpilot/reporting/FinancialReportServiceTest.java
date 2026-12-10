package com.stockpilot.reporting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.stockpilot.invoice.InvoicePaymentRepository;
import com.stockpilot.invoice.InvoiceRepository;
import com.stockpilot.invoice.SupplierBillRepository;
import com.stockpilot.invoice.SupplierPaymentRepository;
import com.stockpilot.orders.CustomerReturnRepository;
import com.stockpilot.orders.SalesOrderRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FinancialReportServiceTest {
    @Mock SalesOrderRepository orders;
    @Mock CustomerReturnRepository returns;
    @Mock InvoiceRepository invoices;
    @Mock InvoicePaymentRepository invoicePayments;
    @Mock SupplierBillRepository supplierBills;
    @Mock SupplierPaymentRepository supplierPayments;
    @InjectMocks FinancialReportService reports;

    @Test
    void calculatesReceivablesAndSupplierCashFlowFromRecordedLedgers() {
        when(orders.findAllByStatusIn(anyCollection())).thenReturn(List.of());
        when(returns.findAll()).thenReturn(List.of());
        when(invoices.sumTotalExcludingStatuses(anyCollection())).thenReturn(new BigDecimal("100.00"));
        when(invoicePayments.sumAllActive()).thenReturn(new BigDecimal("60.00"));
        when(invoices.sumTaxPaidExcludingStatuses(anyCollection())).thenReturn(new BigDecimal("5.00"));
        when(supplierBills.sumAllAmounts()).thenReturn(new BigDecimal("80.00"));
        when(supplierPayments.sumAllActive()).thenReturn(new BigDecimal("30.00"));

        FinancialReportService.FinancialSummary result = reports.summary(true);

        assertEquals(new BigDecimal("40.00"), result.customerOutstanding());
        assertEquals(new BigDecimal("80.00"), result.purchaseExpenditure());
        assertEquals(new BigDecimal("50.00"), result.supplierOutstanding());
        assertEquals(new BigDecimal("30.00"), result.netCashFlow());
        assertEquals(new BigDecimal("5.00"), result.salesTaxCollected());
    }

    @Test
    void omitsSupplierFinanceForSalesScopedReport() {
        when(orders.findAllByStatusIn(anyCollection())).thenReturn(List.of());
        when(returns.findAll()).thenReturn(List.of());
        when(invoices.sumTotalExcludingStatuses(anyCollection())).thenReturn(BigDecimal.ZERO);
        when(invoicePayments.sumAllActive()).thenReturn(BigDecimal.ZERO);
        when(invoices.sumTaxPaidExcludingStatuses(anyCollection())).thenReturn(BigDecimal.ZERO);

        FinancialReportService.FinancialSummary result = reports.summary(false);

        assertEquals(null, result.purchaseExpenditure());
        assertEquals(null, result.supplierPaymentsMade());
        assertEquals(null, result.supplierOutstanding());
        verifyNoInteractions(supplierBills, supplierPayments);
    }
}

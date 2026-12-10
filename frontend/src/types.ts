export type Role = "ADMIN" | "MANAGER" | "INVENTORY_STAFF" | "SALES_STAFF";

export interface SessionUser {
  id: number;
  name: string;
  email: string;
  role: Role;
}

export interface Product {
  id: number;
  sku: string;
  name: string;
  description?: string;
  categoryId: number;
  category: string;
  supplierId?: number | null;
  supplier?: string | null;
  unit: string;
  costPrice?: number | null;
  sellingPrice: number;
  reorderThreshold: number;
  quantityOnHand: number;
  quantityReserved: number;
  active: boolean;
}

export interface OrderSummary {
  id: number;
  orderNumber: string;
  customerId?: number;
  customerName?: string;
  supplierName?: string;
  supplierId?: number;
  status: string;
  total: number;
  subtotal?: number;
  taxAmount?: number;
  discountAmount?: number;
  expectedDeliveryDate?: string;
  notes?: string;
  createdAt: string;
  items?: Array<{
    itemId: number;
    productId: number;
    productName: string;
    quantity: number;
    receivedQuantity: number;
    fulfilledQuantity?: number;
    unitPrice: number;
  }>;
}

export interface FulfillmentOrder {
  id: number;
  orderNumber: string;
  customerName: string;
  status: string;
  items: Array<{ itemId: number; productName: string; sku: string; quantity: number; fulfilledQuantity: number }>;
}

export interface Category { id: number; name: string; description?: string; active: boolean }
export interface Supplier { id: number; name: string; active: boolean }
export interface Customer { id: number; name: string; active: boolean }
export interface Invoice {
  id: number;
  invoiceNumber: string;
  orderId: number;
  orderNumber: string;
  customerName: string;
  customerEmail?: string;
  issuedAt?: string | null;
  dueDate?: string | null;
  status: "DRAFT" | "ISSUED" | "PARTIALLY_PAID" | "PAID" | "OVERDUE" | "CANCELLED";
  billingAddress?: string | null;
  subtotal: number;
  discountAmount: number;
  taxAmount: number;
  total: number;
  amountPaid: number;
  balance: number;
  items?: Array<{ id: number; productName: string; productDescription?: string | null; quantity: number; unitPrice: number; lineTotal: number }>;
  payments?: Array<{ id: number; amount: number; method: string; reference?: string | null; paidAt: string; reversed: boolean; recordedBy: string }>;
}
export interface SupplierBill {
  id: number;
  supplierId: number;
  supplierName: string;
  purchaseOrderId: number;
  purchaseOrderNumber: string;
  supplierInvoiceNumber: string;
  issuedDate: string;
  dueDate?: string | null;
  amount: number;
  amountPaid: number;
  balance: number;
  status: "OPEN" | "PARTIALLY_PAID" | "PAID" | "OVERDUE";
  payments: Array<{ id: number; amount: number; method: string; reference?: string | null; paidAt: string; reversed: boolean; recordedBy: string }>;
}
export interface FinancialSummary {
  grossSales: number;
  salesTaxCollected: number;
  returns: number;
  netRevenue: number;
  customerPaymentsReceived: number;
  customerOutstanding: number;
  purchaseExpenditure?: number;
  supplierPaymentsMade?: number;
  supplierOutstanding?: number;
  netCashFlow: number;
}
export interface Notification { id: number; productId?: number; message: string; audience?: string; resolved: boolean; createdAt: string }

export interface DashboardData {
  activeProducts: number;
  totalStockQuantity: number;
  suppliers: number;
  activeCustomers: number;
  stockValue: number;
  outOfStockCount: number;
  pendingPurchases: number;
  pendingSales: number;
  completedOrders: number;
  lowStockCount: number;
  salesTotal: number;
  purchaseTotal: number;
  pendingPurchaseValue?: number;
  salesSeries: Array<{ label: string; sales: number }>;
  purchaseSeries: Array<{ label: string; amount: number }>;
  categoryDistribution: Array<{ label: string; count: number }>;
  orderStatusDistribution: Array<{ label: string; count: number }>;
  recentOrders: OrderSummary[];
  lowStockProducts: Product[];
}

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
}

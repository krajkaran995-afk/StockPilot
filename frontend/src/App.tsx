import { Fragment, useMemo, useRef, useState } from "react";
import { Link, Navigate, Outlet, Route, Routes, useLocation, useNavigate } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { z } from "zod";
import {
  Activity, AlertTriangle, ArrowDownRight, ArrowUpRight, BarChart3, Bell, Boxes,
  ChevronDown, ChevronLeft, ChevronRight, CircleHelp, ClipboardList, CreditCard,
  FileText, LayoutDashboard, LogOut, Menu, Moon, Package, Plus, Search, Settings,
  ShieldCheck, ShoppingBag, ShoppingCart, Sun, Truck, Users, X, History, Sparkles, PackageCheck, RotateCcw, TrendingUp,
} from "lucide-react";
import { api, getErrorMessage } from "./lib/api";
import type { Category, Customer, DashboardData, FinancialSummary, FulfillmentOrder, Invoice, Notification, OrderSummary, Page, Product, SessionUser, Supplier, SupplierBill } from "./types";

const navItems = [
  { label: "Overview", to: "/", icon: LayoutDashboard, permission: "dashboard" },
  { label: "Inventory", to: "/inventory", icon: Boxes, permission: "inventory" },
  { label: "Products", to: "/products", icon: Package, permission: "catalog" },
  { label: "Categories", to: "/categories", icon: ClipboardList, permission: "catalog" },
  { label: "Suppliers", to: "/suppliers", icon: Truck, permission: "suppliers" },
  { label: "Purchase orders", to: "/purchase-orders", icon: ShoppingCart, permission: "purchaseOrders" },
  { label: "Goods receiving", to: "/goods-receiving", icon: PackageCheck, permission: "receiving" },
  { label: "Supplier returns", to: "/supplier-returns", icon: RotateCcw, permission: "receiving" },
  { label: "Purchase analytics", to: "/purchase-analytics", icon: TrendingUp, permission: "purchaseAnalytics" },
  { label: "Supplier bills", to: "/supplier-bills", icon: CreditCard, permission: "purchaseAnalytics" },
  { label: "Sales orders", to: "/sales-orders", icon: ShoppingBag, permission: "salesOrders" },
  { label: "Sales analytics", to: "/sales-analytics", icon: TrendingUp, permission: "salesAnalytics" },
  { label: "Fulfillment queue", to: "/fulfillment-queue", icon: PackageCheck, permission: "fulfillment" },
  { label: "Customers", to: "/customers", icon: Users, permission: "customers" },
  { label: "Invoices", to: "/invoices", icon: FileText, permission: "invoices" },
  { label: "Financial reports", to: "/financial-reports", icon: CreditCard, permission: "financialReports" },
  { label: "Reports", to: "/reports", icon: BarChart3, permission: "reports" },
  { label: "Notifications", to: "/notifications", icon: Bell, permission: "notifications" },
  { label: "AI Assistant", to: "/ai-assistant", icon: Sparkles, permission: "ai" },
];

type Permission = "dashboard" | "catalog" | "inventory" | "suppliers" | "purchaseOrders" | "receiving" | "purchaseAnalytics" | "salesOrders" | "salesAnalytics" | "fulfillment" | "customers" | "invoices" | "financialReports" | "reports" | "notifications" | "ai" | "users" | "audit" | "settings";

const rolePermissions: Record<SessionUser["role"], readonly Permission[]> = {
  ADMIN: ["dashboard", "catalog", "inventory", "suppliers", "purchaseOrders", "receiving", "purchaseAnalytics", "salesOrders", "salesAnalytics", "fulfillment", "customers", "invoices", "financialReports", "reports", "notifications", "ai", "users", "audit", "settings"],
  MANAGER: ["dashboard", "catalog", "inventory", "suppliers", "purchaseOrders", "receiving", "purchaseAnalytics", "salesOrders", "salesAnalytics", "fulfillment", "customers", "invoices", "financialReports", "reports", "notifications", "ai"],
  INVENTORY_STAFF: ["dashboard", "catalog", "inventory", "suppliers", "receiving", "fulfillment", "reports", "notifications"],
  SALES_STAFF: ["dashboard", "catalog", "salesOrders", "salesAnalytics", "customers", "invoices", "financialReports", "reports", "notifications"],
};

function canAccess(permission: Permission): boolean {
  const user = getUser();
  return Boolean(user && rolePermissions[user.role]?.includes(permission));
}

function hasRole(...roles: SessionUser["role"][]): boolean {
  const user = getUser();
  return Boolean(user && roles.includes(user.role));
}

function getUser(): SessionUser | null {
  const rawUser = localStorage.getItem("stockpilot-user");
  if (!rawUser) return null;
  try {
    return JSON.parse(rawUser) as SessionUser;
  } catch {
    localStorage.removeItem("stockpilot-user");
    return null;
  }
}

function Guard() {
  return getUser() ? <Outlet /> : <Navigate to="/login" replace />;
}

function ProtectedRoute({ permission, children }: { permission: Permission; children: React.ReactNode }) {
  return canAccess(permission) ? <>{children}</> : <Navigate to="/" replace />;
}

function AppLayout() {
  const location = useLocation();
  const navigate = useNavigate();
  const [mobileNav, setMobileNav] = useState(false);
  const [collapsed, setCollapsed] = useState(false);
  const [darkMode, setDarkMode] = useState(() => localStorage.getItem("stockpilot-theme") === "dark");
  const [profileOpen, setProfileOpen] = useState(false);
  const user = getUser();
  const notifications = useQuery({
    queryKey: ["notifications"],
    queryFn: async () => (await api.get<Page<Notification>>("/notifications", { params: { page: 0, size: 20 } })).data,
  });
  const unreadNotifications = notifications.data?.content.filter((item) => !item.resolved).length ?? 0;
  const currentPage = location.pathname === "/audit-logs" ? "Audit logs" : navItems.find((item) => item.to === location.pathname)?.label ?? "Overview";

  function signOut() {
    localStorage.removeItem("stockpilot-token");
    localStorage.removeItem("stockpilot-user");
    navigate("/login");
  }

  return (
    <div className={`app-shell ${darkMode ? "dark-mode" : ""}`}>
      {mobileNav && <button className="mobile-scrim" aria-label="Close navigation" onClick={() => setMobileNav(false)} />}
      <aside className={`sidebar ${collapsed ? "collapsed" : ""} ${mobileNav ? "mobile-open" : ""}`}>
        <div className="brand">
          <div className="brand-mark"><Boxes size={21} strokeWidth={2.5} /></div>
          {!collapsed && <div><strong>stockpilot</strong><span>ENTERPRISE</span></div>}
          <button className="icon-button mobile-close" onClick={() => setMobileNav(false)} aria-label="Close menu"><X size={19} /></button>
        </div>
        {!collapsed && <div className="workspace-switch"><span className="workspace-dot" /> Northstar Retail <ChevronDown size={14} /></div>}
        <div className="nav-caption">{!collapsed && "WORKSPACE"}</div>
        <nav className="sidebar-nav" aria-label="Main navigation">
          {navItems.filter(({ permission }) => canAccess(permission as Permission)).map(({ label, to, icon: Icon }) => (
            <Link key={to} to={to} title={collapsed ? label : undefined}
              className={`nav-link ${location.pathname === to ? "active" : ""}`}
              onClick={() => setMobileNav(false)}>
              <Icon size={18} /><span>{label}</span>
              {label === "Inventory" && !collapsed && <span className="nav-count">3</span>}
            </Link>
          ))}
        </nav>
        <div className="nav-caption admin-caption">{!collapsed && "ADMINISTRATION"}</div>
        <nav className="sidebar-nav" aria-label="Administration">
          {canAccess("settings") && <Link className="nav-link" to="/settings" title={collapsed ? "Settings" : undefined}><Settings size={18} /><span>Settings</span></Link>}
          {canAccess("users") && <Link className="nav-link" to="/users" title={collapsed ? "User management" : undefined}><ShieldCheck size={18} /><span>User management</span></Link>}
          {canAccess("audit") && <Link className="nav-link" to="/audit-logs" title={collapsed ? "Audit logs" : undefined}><History size={18} /><span>Audit logs</span></Link>}
        </nav>
        <div className="sidebar-bottom">
          {!collapsed && <div className="help-card"><div className="help-icon"><CircleHelp size={17} /></div><strong>Need a hand?</strong><span>Explore our help center</span><button>Visit help center <ChevronRight size={13} /></button></div>}
          <button className="collapse-button" onClick={() => setCollapsed(!collapsed)} aria-label="Toggle sidebar">
            {collapsed ? <ChevronRight size={16} /> : <><ChevronLeft size={16} /><span>Collapse sidebar</span></>}
          </button>
        </div>
      </aside>
      <section className="main-column">
        <header className="topbar">
          <button className="icon-button menu-button" aria-label="Open menu" onClick={() => setMobileNav(true)}><Menu size={20} /></button>
          <div className="breadcrumbs"><span>Workspace</span><ChevronRight size={14} /><strong>{currentPage}</strong></div>
          <label className="global-search"><Search size={16} /><input placeholder="Search anything..." aria-label="Search anything" /><kbd>⌘ K</kbd></label>
          <button className="icon-button theme-toggle" aria-label="Toggle theme" onClick={() => {
            setDarkMode((current) => {
              const next = !current;
              localStorage.setItem("stockpilot-theme", next ? "dark" : "light");
              return next;
            });
          }}>{darkMode ? <Sun size={18} /> : <Moon size={18} />}</button>
          <button className="icon-button notification-button" aria-label="Notifications" onClick={() => navigate("/notifications")}><Bell size={18} />{unreadNotifications > 0 && <i />}</button>
          <div className="profile-wrap">
            <button className="profile-button" onClick={() => setProfileOpen(!profileOpen)} aria-expanded={profileOpen}>
              <div className="avatar">{(user?.name ?? "U").split(" ").map((p) => p[0]).slice(0, 2).join("")}</div>
              <span className="profile-name">{user?.name ?? "User"}<small>{user?.role.replaceAll("_", " ")}</small></span><ChevronDown size={15} />
            </button>
            {profileOpen && <div className="profile-menu"><button onClick={signOut}><LogOut size={15} /> Sign out</button></div>}
          </div>
        </header>
        <main className="page-content"><Outlet /></main>
      </section>
    </div>
  );
}

function LoginPage() {
  const navigate = useNavigate();
  const [error, setError] = useState("");
  const loginSchema = z.object({
    email: z.string().email("Enter a valid work email."),
    password: z.string().min(1, "Enter your password."),
  });
  type LoginCredentials = z.infer<typeof loginSchema>;
  const { register, handleSubmit, formState: { errors } } = useForm<LoginCredentials>({
    resolver: zodResolver(loginSchema),
  });
  const mutation = useMutation({
    mutationFn: async (credentials: LoginCredentials) => (await api.post("/auth/login", credentials)).data as { token: string; user: SessionUser },
    onSuccess: (data) => {
      localStorage.setItem("stockpilot-token", data.token);
      localStorage.setItem("stockpilot-user", JSON.stringify(data.user));
      navigate("/");
    },
    onError: (reason) => setError(getErrorMessage(reason)),
  });
  return (
    <div className="login-page">
      <div className="login-art"><div className="login-art-brand"><div className="brand-mark"><Boxes size={21} /></div><strong>stockpilot</strong><span>ENTERPRISE</span></div>
        <div className="login-art-copy"><span className="eyebrow light-eyebrow">INVENTORY, IN SYNC</span><h1>Everything in its right place.</h1><p>Keep stock moving, orders flowing, and your business one step ahead.</p>
          <div className="login-art-stats"><div><strong>98.6%</strong><span>Order accuracy</span></div><div><strong>24/7</strong><span>Real-time visibility</span></div></div>
        </div><span className="login-art-foot">BUILT FOR BETTER OPERATIONS</span></div>
      <div className="login-panel"><form className="login-form" onSubmit={handleSubmit((credentials) => { setError(""); mutation.mutate(credentials); })}>
        <div className="login-form-head"><span className="eyebrow">WELCOME BACK</span><h2>Sign in to StockPilot</h2><p>Enter your work credentials to continue.</p></div>
        <label className="field-label">Work email<input type="email" autoComplete="username" {...register("email")} placeholder="you@company.com" /></label>
        {errors.email && <span className="field-error">{errors.email.message}</span>}
        <label className="field-label">Password<input type="password" autoComplete="current-password" {...register("password")} placeholder="Enter your password" /></label>
        {errors.password && <span className="field-error">{errors.password.message}</span>}
        {error && <div role="alert" className="inline-error"><AlertTriangle size={16} />{error}</div>}
        <button className="button button-primary login-submit" disabled={mutation.isPending}>{mutation.isPending ? "Signing in..." : "Sign in"} <ChevronRight size={17} /></button>
        <p className="login-security"><ShieldCheck size={15} /> Your workspace is secured with encrypted access.</p>
      </form><span className="login-footer">© 2026 StockPilot, Inc. <a href="mailto:support@stockpilot.local">Contact support</a></span></div>
    </div>
  );
}

function PageHeader({ eyebrow, title, description, action }: { eyebrow: string; title: string; description: string; action?: React.ReactNode }) {
  return <div className="page-header"><div><div className="eyebrow">{eyebrow}</div><h1>{title}</h1><p>{description}</p></div>{action}</div>;
}

function MetricCard({ title, value, change, note, icon: Icon, tone }: { title: string; value: string; change?: string; note: string; icon: typeof Package; tone: string }) {
  return <article className="metric-card"><div className="metric-top"><span>{title}</span><div className={`metric-icon ${tone}`}><Icon size={18} /></div></div><div className="metric-value">{value}</div><div className="metric-foot">{change && <span className={change.startsWith("-") ? "trend-down" : "trend-up"}>{change.startsWith("-") ? <ArrowDownRight size={14} /> : <ArrowUpRight size={14} />}{change}</span>}<span>{note}</span></div></article>;
}

function ErrorState({ error, retry }: { error: unknown; retry?: () => void }) {
  return <div className="state-card error-state" role="alert"><div className="state-icon danger"><AlertTriangle size={20} /></div><h3>We couldn’t load this data</h3><p>{getErrorMessage(error)}</p>{retry && <button className="button button-secondary" onClick={retry}>Try again</button>}</div>;
}

function EmptyState({ title, detail }: { title: string; detail: string }) {
  return <div className="empty-state"><div className="empty-icon"><Package size={20} /></div><strong>{title}</strong><span>{detail}</span></div>;
}

function StatusBadge({ status }: { status: string }) {
  const tone = ["RECEIVED", "FULFILLED", "ACTIVE"].includes(status.toUpperCase()) ? "good" :
    ["PARTIALLY_RECEIVED", "SUBMITTED", "CONFIRMED", "PENDING"].includes(status.toUpperCase()) ? "warning" :
      ["CANCELLED", "INACTIVE"].includes(status.toUpperCase()) ? "muted" : "neutral";
  return <span className={`status-badge ${tone}`}><i />{status.replaceAll("_", " ").toLowerCase().replace(/^\w/, (c) => c.toUpperCase())}</span>;
}

function DashboardPage() {
  const [range, setRange] = useState("30");
  const query = useQuery({
    queryKey: ["dashboard", range],
    queryFn: async () => (await api.get<DashboardData>("/reports/dashboard", { params: { days: range } })).data,
  });
  const data = query.data;
  const maxSales = Math.max(...(data?.salesSeries.map((point) => point.sales) ?? [1]), 1);
  return <>
    <PageHeader eyebrow="OPERATIONS OVERVIEW" title={`Good morning, ${getUser()?.name.split(" ")[0] || "there"}.`} description="Here’s what’s happening across your operations today."
      action={<button className="button button-secondary" onClick={() => query.refetch()}><Activity size={16} /> Refresh data</button>} />
    {query.isPending ? <div className="metric-grid">{Array.from({ length: 9 }, (_, index) => <div className="metric-skeleton" key={index} />)}</div>
      : query.isError ? <ErrorState error={query.error} retry={() => query.refetch()} />
      : data && <>
        <div className="metric-grid">
          <MetricCard title="Active products" value={(data.activeProducts ?? 0).toLocaleString()} note="In your catalogue" icon={Package} tone="blue" />
          <MetricCard title="Total stock" value={(data.totalStockQuantity ?? 0).toLocaleString()} note="Units on hand" icon={Boxes} tone="slate" />
          {canAccess("purchaseAnalytics") && <MetricCard title="Stock valuation" value={money(data.stockValue)} note="Current inventory value" icon={CreditCard} tone="violet" />}
          <MetricCard title="Out of stock" value={String(data.outOfStockCount ?? 0)} note="No units available" icon={AlertTriangle} tone="red" />
          {canAccess("purchaseAnalytics") && <MetricCard title="Pending purchases" value={String(data.pendingPurchases ?? 0)} note="Awaiting receipt" icon={ShoppingCart} tone="amber" />}
          <MetricCard title="Pending sales" value={String(data.pendingSales ?? 0)} note="Need attention" icon={ShoppingBag} tone="green" />
          <MetricCard title="Low stock items" value={String(data.lowStockCount ?? 0)} note="At or below reorder point" icon={AlertTriangle} tone="red" />
          {canAccess("purchaseAnalytics") && <MetricCard title="Suppliers" value={String(data.suppliers ?? 0)} note="Active partners" icon={Truck} tone="slate" />}
          <MetricCard title="Customers" value={String(data.activeCustomers ?? 0)} note="Active accounts" icon={Users} tone="green" />
        </div>
        <div className="dashboard-grid">
          <section className="panel sales-panel"><div className="panel-heading"><div><h2>Sales overview</h2><p>Revenue performance over time</p></div><select aria-label="Sales date range" value={range} onChange={(event) => setRange(event.target.value)}><option value="7">Last 7 days</option><option value="30">Last 30 days</option><option value="90">Last 90 days</option></select></div>
            <div className="sales-total">{money(data.salesTotal)} <span className="sales-caption">in selected period</span></div>
            <div className="dashboard-totals">{canAccess("purchaseAnalytics") && <span><strong>{money(data.purchaseTotal)}</strong>Purchase expenditure</span>}<span><strong>{String(data.completedOrders)}</strong>Completed orders</span></div>
            {data.salesSeries.length ? <div className="bar-chart" aria-label="Sales over time chart">{data.salesSeries.map((point) => <div className="bar-column" key={point.label} title={`${point.label}: ${money(point.sales)}`}><div className="bar-track"><div className="bar-fill" style={{ height: `${Math.max((point.sales / maxSales) * 100, point.sales ? 5 : 0)}%` }} /></div><span>{point.label}</span></div>)}</div>
              : <EmptyState title="No sales in this period" detail="Sales activity will appear here when orders are completed." />}
          </section>
          <section className="panel stock-panel"><div className="panel-heading"><div><h2>Stock health</h2><p>Products to keep an eye on</p></div><Link to="/inventory" className="text-link">View inventory <ChevronRight size={14} /></Link></div>
            {data.lowStockProducts.length ? data.lowStockProducts.slice(0, 5).map((product) => <div className="stock-row" key={product.id}><div className="product-avatar">{product.name.slice(0, 1)}</div><div className="stock-product"><strong>{product.name}</strong><span>{product.sku}</span></div><div className="stock-level"><strong>{product.quantityOnHand}</strong><span>of {product.reorderThreshold} min</span></div><span className="stock-warning"><AlertTriangle size={14} /></span></div>)
              : <EmptyState title="Stock looks healthy" detail="No products are at their reorder threshold." />}
          </section>
        </div>
        <div className="analytics-grid">
          {canAccess("purchaseAnalytics") && <section className="panel analytics-panel"><div className="panel-heading"><div><h2>Purchase trends</h2><p>Expenditure by period</p></div></div>
            {(data.purchaseSeries ?? []).some((point) => point.amount > 0)
              ? <div className="compact-bars" aria-label="Purchase trend chart">{(data.purchaseSeries ?? []).map((point) => {
                  const max = Math.max(...(data.purchaseSeries ?? []).map((item) => item.amount), 1);
                  return <div className="compact-bar" key={point.label} title={`${point.label}: ${money(point.amount)}`}><span>{point.label}</span><div><i style={{ height: `${Math.max((point.amount / max) * 100, point.amount ? 5 : 0)}%` }} /></div></div>;
                })}</div>
              : <EmptyState title="No purchase expenditure" detail="Received purchase activity will appear here." />}
          </section>}
          <section className="panel analytics-panel"><div className="panel-heading"><div><h2>Category distribution</h2><p>Active products by category</p></div></div>
            {(data.categoryDistribution ?? []).length
              ? <div className="distribution-list">{(data.categoryDistribution ?? []).slice(0, 6).map((item) => <div key={item.label}><span>{item.label}</span><strong>{item.count}</strong></div>)}</div>
              : <EmptyState title="No categories" detail="Active product categories will appear here." />}
          </section>
          <section className="panel analytics-panel"><div className="panel-heading"><div><h2>Order status</h2><p>Current operation distribution</p></div></div>
            <div className="distribution-list">{(data.orderStatusDistribution ?? []).map((item) => <div key={item.label}><span>{item.label}</span><strong>{item.count}</strong></div>)}</div>
          </section>
        </div>
        <section className="panel orders-panel"><div className="panel-heading"><div><h2>Recent orders</h2><p>Your latest purchase and sales activity</p></div><Link to="/sales-orders" className="text-link">All orders <ChevronRight size={14} /></Link></div><OrderTable orders={data.recentOrders} /></section>
      </>}
  </>;
}

function money(amount: number) {
  return new Intl.NumberFormat("en-US", { style: "currency", currency: "USD", maximumFractionDigits: 0 }).format(amount ?? 0);
}

function OrderTable({ orders }: { orders: OrderSummary[] }) {
  return orders.length ? <div className="table-scroll"><table><thead><tr><th>ORDER</th><th>CUSTOMER / SUPPLIER</th><th>CREATED</th><th>STATUS</th><th className="numeric">TOTAL</th></tr></thead><tbody>
    {orders.map((order) => <tr key={order.orderNumber}><td><strong className="order-number">{order.orderNumber}</strong></td><td>{order.customerName ?? order.supplierName ?? "—"}</td><td>{new Date(order.createdAt).toLocaleDateString()}</td><td><StatusBadge status={order.status} /></td><td className="numeric">{money(order.total)}</td></tr>)}
  </tbody></table></div> : <EmptyState title="No recent orders" detail="Orders will show here as your team gets moving." />;
}

function ProductPage({ inventoryOnly = false }: { inventoryOnly?: boolean }) {
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [sort, setSort] = useState("name,asc");
  const [activeFilter, setActiveFilter] = useState("true");
  const [stockStatus, setStockStatus] = useState("");
  const [categoryFilter, setCategoryFilter] = useState("");
  const [supplierFilter, setSupplierFilter] = useState("");
  const [showForm, setShowForm] = useState(false);
  const [editingProduct, setEditingProduct] = useState<Product | null>(null);
  const [selectedProductId, setSelectedProductId] = useState<number | null>(null);
  const [showAdjustment, setShowAdjustment] = useState(false);
  const [formError, setFormError] = useState("");
  const [importMessage, setImportMessage] = useState("");
  const importInput = useRef<HTMLInputElement>(null);
  const queryClient = useQueryClient();
  const categoryQuery = useQuery({
    queryKey: ["categories"],
    queryFn: async () => (await api.get<Page<Category>>("/categories", { params: { page: 0, size: 100 } })).data,
    enabled: true,
  });
  const supplierQuery = useQuery({
    queryKey: ["suppliers", "product-form"],
    queryFn: async () => (await api.get<Page<Supplier>>("/suppliers", { params: { page: 0, size: 100 } })).data,
    enabled: canAccess("suppliers"),
  });
  const title = inventoryOnly ? "Inventory" : "Products";
  const query = useQuery({
    queryKey: ["products", search, page, pageSize, sort, activeFilter, stockStatus, categoryFilter, supplierFilter],
    queryFn: async () => (await api.get<Page<Product>>("/products", { params: {
      search, page, size: pageSize, sort, active: activeFilter === "all" ? undefined : activeFilter === "true",
      stockStatus: stockStatus || undefined, categoryId: categoryFilter || undefined,
      supplierId: supplierFilter || undefined,
    } })).data,
    refetchInterval: inventoryOnly ? 15_000 : false,
  });
  const productDetail = useQuery({
    queryKey: ["product", selectedProductId],
    queryFn: async () => (await api.get<Product>(`/products/${selectedProductId}`)).data,
    enabled: selectedProductId !== null,
  });
  const inventoryMetrics = useQuery({
    queryKey: ["dashboard", "inventory"],
    queryFn: async () => (await api.get<DashboardData>("/reports/dashboard")).data,
    enabled: inventoryOnly,
  });
  const mutation = useMutation({
    mutationFn: async ({ form, id }: { form: FormData; id: number | null }) => (await api.request<Product>({
      method: id ? "put" : "post",
      url: id ? `/products/${id}` : "/products",
      data: {
      sku: form.get("sku"), name: form.get("name"), description: form.get("description"),
      categoryId: Number(form.get("categoryId")), supplierId: form.get("supplierId") ? Number(form.get("supplierId")) : null,
      unit: form.get("unit") || "each",
      costPrice: Number(form.get("costPrice")), sellingPrice: Number(form.get("sellingPrice")),
      reorderThreshold: Number(form.get("reorderThreshold")),
      },
    })).data,
    onSuccess: () => {
      setShowForm(false); setEditingProduct(null); setFormError("");
      void queryClient.invalidateQueries({ queryKey: ["products"] });
      void queryClient.invalidateQueries({ queryKey: ["product"] });
      void queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    },
    onError: (error) => setFormError(getErrorMessage(error)),
  });
  const importProducts = useMutation({
    mutationFn: async (csv: string) => (await api.post<{ imported: number }>("/products/import", csv, {
      headers: { "Content-Type": "text/csv" },
    })).data,
    onSuccess: (result) => {
      setImportMessage(`${result.imported} products imported.`);
      setFormError("");
      void queryClient.invalidateQueries({ queryKey: ["products"] });
      void queryClient.invalidateQueries({ queryKey: ["product"] });
      void queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    },
    onError: (error) => { setImportMessage(""); setFormError(getErrorMessage(error)); },
  });
  const deactivate = useMutation({
    mutationFn: async (id: number) => api.delete(`/products/${id}`),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["products"] });
      void queryClient.invalidateQueries({ queryKey: ["product"] });
      void queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    },
    onError: (error) => setFormError(getErrorMessage(error)),
  });
  const adjustment = useMutation({
    mutationFn: async (form: FormData) => api.post(`/inventory/${form.get("productId")}/adjustments`, {
      quantityDelta: Number(form.get("quantityDelta")), reason: form.get("reason"),
    }),
    onSuccess: () => {
      setShowAdjustment(false); setFormError("");
      void queryClient.invalidateQueries({ queryKey: ["products"] });
      void queryClient.invalidateQueries({ queryKey: ["product"] });
      void queryClient.invalidateQueries({ queryKey: ["stock-movements"] });
      void queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    },
    onError: (error) => setFormError(getErrorMessage(error)),
  });
  const movements = useQuery({
    queryKey: ["stock-movements"],
    queryFn: async () => (await api.get<Page<{ id: number; productName: string; sku: string; actorName: string; type: string; quantity: number; reason: string; createdAt: string }>>("/stock-movements", { params: { page: 0, size: 10, sort: "createdAt,desc" } })).data,
    enabled: inventoryOnly,
    refetchInterval: inventoryOnly ? 15_000 : false,
  });
  const products = query.data?.content ?? [];
  return <>
    <PageHeader eyebrow={inventoryOnly ? "STOCK CONTROL" : "CATALOGUE"} title={title} description={inventoryOnly ? "Monitor available stock and spot items that need replenishing." : "Manage your products, pricing, and reorder thresholds."}
      action={inventoryOnly
        ? (canAccess("inventory") && hasRole("ADMIN", "MANAGER", "INVENTORY_STAFF") ? <button className="button button-primary" onClick={() => setShowAdjustment(!showAdjustment)}><Plus size={16} /> Adjust stock</button> : undefined)
        : (canAccess("catalog") && hasRole("ADMIN", "MANAGER") ? <div className="header-actions">
          <button className="button button-secondary" onClick={async () => {
            try {
              const response = await api.get<Blob>("/products/export", { responseType: "blob" });
              const url = URL.createObjectURL(response.data);
              const anchor = document.createElement("a");
              anchor.href = url;
              anchor.download = "stockpilot-products.csv";
              anchor.click();
              window.setTimeout(() => URL.revokeObjectURL(url), 1000);
            } catch (error) {
              setFormError(getErrorMessage(error));
            }
          }}>Export CSV</button>
          <button className="button button-secondary" disabled={importProducts.isPending} onClick={() => importInput.current?.click()}>{importProducts.isPending ? "Importing..." : "Import CSV"}</button>
          <input ref={importInput} className="visually-hidden" type="file" accept=".csv,text/csv" aria-label="Import product CSV" onChange={async (event) => {
            const file = event.currentTarget.files?.[0];
            if (file) importProducts.mutate(await file.text());
            event.currentTarget.value = "";
          }} />
          <button className="button button-primary" onClick={() => { setEditingProduct(null); setShowForm(!showForm); }}><Plus size={16} /> Add product</button>
        </div> : undefined)} />
    {inventoryOnly && <div className="metric-grid inventory-metrics">
      {inventoryMetrics.isPending ? Array.from({ length: 4 }, (_, index) => <div className="metric-skeleton" key={index} />)
        : inventoryMetrics.isError ? <ErrorState error={inventoryMetrics.error} retry={() => inventoryMetrics.refetch()} />
        : inventoryMetrics.data && <>
          <MetricCard title="Units on hand" value={(inventoryMetrics.data.totalStockQuantity ?? 0).toLocaleString()} note="Current physical stock" icon={Boxes} tone="blue" />
          <MetricCard title="Inventory valuation" value={money(inventoryMetrics.data.stockValue)} note="Based on cost price" icon={CreditCard} tone="violet" />
          <MetricCard title="Low stock" value={String(inventoryMetrics.data.lowStockCount ?? 0)} note="At or below reorder level" icon={AlertTriangle} tone="amber" />
          <MetricCard title="Out of stock" value={String(inventoryMetrics.data.outOfStockCount ?? 0)} note="Active products at zero" icon={Package} tone="red" />
        </>}
    </div>}
    {importMessage && <div className="success-message" role="status">{importMessage}</div>}
    {formError && !showForm && !showAdjustment && <div role="alert" className="inline-error">{formError}</div>}
    {showForm && <form key={editingProduct?.id ?? "new-product"} className="panel product-form" onSubmit={(event) => { event.preventDefault(); mutation.mutate({ form: new FormData(event.currentTarget), id: editingProduct?.id ?? null }); }}><div className="panel-heading"><div><h2>{editingProduct ? "Edit product" : "New product"}</h2><p>{editingProduct ? "Update product information; stock balances remain unchanged." : "Add an item to your catalogue."}</p></div><button type="button" className="icon-button" onClick={() => { setShowForm(false); setEditingProduct(null); }} aria-label="Close form"><X size={18} /></button></div>
      <div className="form-grid"><label className="field-label">SKU<input name="sku" required maxLength={60} placeholder="e.g. HME-204" defaultValue={editingProduct?.sku ?? ""} /></label><label className="field-label">Product name<input name="name" required maxLength={160} placeholder="Product name" defaultValue={editingProduct?.name ?? ""} /></label>
        <label className="field-label">Description<input name="description" maxLength={1000} placeholder="Product description" defaultValue={editingProduct?.description ?? ""} /></label>
        <label className="field-label">Cost price<input name="costPrice" type="number" min="0" step="0.01" required defaultValue={editingProduct?.costPrice ?? ""} /></label><label className="field-label">Selling price<input name="sellingPrice" type="number" min="0.01" step="0.01" required defaultValue={editingProduct?.sellingPrice ?? ""} /></label>
        <label className="field-label">Reorder at<input name="reorderThreshold" type="number" min="0" required defaultValue={editingProduct?.reorderThreshold ?? 10} /></label><label className="field-label">Unit<input name="unit" defaultValue={editingProduct?.unit ?? "each"} required /></label>
        <label className="field-label">Category<select name="categoryId" required defaultValue={editingProduct?.categoryId ?? ""}><option value="" disabled>Select category</option>{categoryQuery.data?.content.map((category) => <option key={category.id} value={category.id}>{category.name}{category.active ? "" : " (inactive)"}</option>)}</select></label>
        <label className="field-label">Preferred supplier<select name="supplierId" defaultValue={editingProduct?.supplierId ?? ""}><option value="">No preferred supplier</option>{supplierQuery.data?.content.map((supplier) => <option key={supplier.id} value={supplier.id}>{supplier.name}</option>)}</select></label></div>
      {categoryQuery.isError && <div role="alert" className="inline-error">Could not load categories. Retry the request before saving.</div>}
      {supplierQuery.isError && <div role="alert" className="inline-error">Could not load suppliers. Retry the request before saving.</div>}
      {formError && <div role="alert" className="inline-error">{formError}</div>}<div className="form-actions"><button type="button" className="button button-secondary" onClick={() => { setShowForm(false); setEditingProduct(null); }}>Cancel</button><button className="button button-primary" disabled={mutation.isPending}>{mutation.isPending ? "Saving..." : editingProduct ? "Save changes" : "Save product"}</button></div></form>}
    {showAdjustment && <form className="panel product-form" onSubmit={(event) => {
      event.preventDefault();
      const form = new FormData(event.currentTarget);
      const delta = Number(form.get("quantityDelta"));
      if (!Number.isInteger(delta) || delta === 0 || !String(form.get("reason") ?? "").trim()) {
        setFormError("Enter a non-zero whole-number quantity and a reason.");
        return;
      }
      setFormError("");
      adjustment.mutate(form);
    }}><div className="panel-heading"><div><h2>Adjust stock</h2><p>Use a positive or negative quantity and record the reason.</p></div><button type="button" className="icon-button" onClick={() => setShowAdjustment(false)} aria-label="Close form"><X size={18} /></button></div>
      <div className="form-grid"><label className="field-label">Product<select name="productId" required defaultValue=""><option value="" disabled>Select a product</option>{products.filter((product) => product.active).map((product) => <option key={product.id} value={product.id}>{product.name} · {product.sku}</option>)}</select></label><label className="field-label">Quantity change<input name="quantityDelta" type="number" step="1" required placeholder="e.g. 5 or -2" /></label><label className="field-label">Reason<input name="reason" required maxLength={300} placeholder="Reason for stock adjustment" /></label></div>
      {formError && <div role="alert" className="inline-error">{formError}</div>}<div className="form-actions"><button type="button" className="button button-secondary" onClick={() => setShowAdjustment(false)}>Cancel</button><button className="button button-primary" disabled={adjustment.isPending}>{adjustment.isPending ? "Adjusting..." : "Apply adjustment"}</button></div></form>}
    {selectedProductId !== null && <section className="panel product-detail">
      {productDetail.isPending ? <div className="table-loading">Loading product details...</div>
        : productDetail.isError ? <ErrorState error={productDetail.error} retry={() => productDetail.refetch()} />
        : productDetail.data && <><div className="panel-heading"><div><div className="eyebrow">PRODUCT DETAIL</div><h2>{productDetail.data.name}</h2><p>{productDetail.data.sku}</p></div><div className="header-actions">
          {hasRole("ADMIN", "MANAGER") && productDetail.data.active && <button className="button button-secondary" onClick={() => { if (productDetail.data) { setEditingProduct(productDetail.data); setShowForm(true); } }}>Edit product</button>}
          <button className="icon-button" aria-label="Close product details" onClick={() => setSelectedProductId(null)}><X size={18} /></button>
        </div></div>
          <dl className="product-detail-grid"><div><dt>Category</dt><dd>{productDetail.data.category}</dd></div>{canAccess("suppliers") && <div><dt>Supplier</dt><dd>{productDetail.data.supplier ?? "—"}</dd></div>}<div><dt>Description</dt><dd>{productDetail.data.description || "—"}</dd></div>{hasRole("ADMIN", "MANAGER") && <div><dt>Cost price</dt><dd>{money(productDetail.data.costPrice ?? 0)}</dd></div>}<div><dt>Selling price</dt><dd>{money(productDetail.data.sellingPrice)}</dd></div><div><dt>Stock</dt><dd>{productDetail.data.quantityOnHand} {productDetail.data.unit}</dd></div><div><dt>Reserved</dt><dd>{productDetail.data.quantityReserved}</dd></div><div><dt>Available</dt><dd>{productDetail.data.quantityOnHand - productDetail.data.quantityReserved}</dd></div><div><dt>Reorder level</dt><dd>{productDetail.data.reorderThreshold}</dd></div><div><dt>Status</dt><dd><StatusBadge status={productDetail.data.active ? "ACTIVE" : "INACTIVE"} /></dd></div></dl>
        </>}
    </section>}
    <section className="panel data-panel"><div className="data-toolbar product-toolbar">
      <label className="table-search"><Search size={16} /><input value={search} onChange={(event) => { setPage(0); setSearch(event.target.value); }} placeholder="Search by name or SKU..." aria-label="Search products" /></label>
      <label className="filter-control">Status<select aria-label="Filter product status" value={activeFilter} onChange={(event) => { setPage(0); setActiveFilter(event.target.value); }}><option value="true">Active</option>{hasRole("ADMIN", "MANAGER") && <><option value="false">Inactive</option><option value="all">All</option></>}</select></label>
      <label className="filter-control">Stock<select aria-label="Filter stock status" value={stockStatus} onChange={(event) => { setPage(0); setStockStatus(event.target.value); }}><option value="">Any stock</option><option value="LOW">Low stock</option><option value="OUT">Out of stock</option><option value="IN_STOCK">In stock</option></select></label>
      <label className="filter-control">Category<select aria-label="Filter category" value={categoryFilter} onChange={(event) => { setPage(0); setCategoryFilter(event.target.value); }}><option value="">All categories</option>{categoryQuery.data?.content.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}</select></label>
      {canAccess("suppliers") && <label className="filter-control">Supplier<select aria-label="Filter supplier" value={supplierFilter} onChange={(event) => { setPage(0); setSupplierFilter(event.target.value); }}><option value="">All suppliers</option>{supplierQuery.data?.content.map((supplier) => <option key={supplier.id} value={supplier.id}>{supplier.name}</option>)}</select></label>}
      <label className="filter-control">Sort<select aria-label="Sort products" value={sort} onChange={(event) => { setPage(0); setSort(event.target.value); }}><option value="name,asc">Name A–Z</option><option value="sku,asc">SKU A–Z</option><option value="quantityOnHand,asc">Stock low to high</option><option value="sellingPrice,desc">Price high to low</option></select></label>
      <label className="filter-control">Rows<select aria-label="Products per page" value={pageSize} onChange={(event) => { setPage(0); setPageSize(Number(event.target.value)); }}><option value={10}>10</option><option value={25}>25</option><option value={50}>50</option></select></label>
      <span className="result-count">{query.data?.totalElements ?? 0} products</span></div>
      {query.isPending ? <div className="table-loading">Loading product data...</div> : query.isError ? <ErrorState error={query.error} retry={() => query.refetch()} /> : products.length ? <div className="table-scroll"><table><thead><tr><th>PRODUCT</th><th>CATEGORY</th>{canAccess("suppliers") && <th>SUPPLIER</th>}<th>ON HAND</th><th>AVAILABLE</th><th>REORDER AT</th><th>STATUS</th>{!inventoryOnly && <th className="numeric">SELLING PRICE</th>}<th>ACTIONS</th></tr></thead><tbody>{products.map((product) => <tr key={product.id}><td><div className="product-cell"><div className="product-avatar">{product.name.slice(0, 1)}</div><div><strong>{product.name}</strong><span>{product.sku}</span></div></div></td><td>{product.category}</td>{canAccess("suppliers") && <td>{product.supplier ?? "—"}</td>}<td>{product.quantityOnHand}</td><td><strong>{product.quantityOnHand - product.quantityReserved}</strong></td><td>{product.reorderThreshold}</td><td><StatusBadge status={product.active ? "ACTIVE" : "INACTIVE"} /></td>{!inventoryOnly && <td className="numeric">{money(product.sellingPrice)}</td>}<td><div className="row-actions"><button className="text-action" onClick={() => setSelectedProductId(product.id)}>View</button>{!inventoryOnly && product.active && hasRole("ADMIN", "MANAGER") && <><button className="text-action" onClick={() => { setEditingProduct(product); setShowForm(true); }}>Edit</button><button className="text-action danger-action" onClick={() => { if (window.confirm(`Deactivate ${product.name}?`)) deactivate.mutate(product.id); }}>Deactivate</button></>}</div></td></tr>)}</tbody></table></div> : <EmptyState title="No products found" detail={search || stockStatus || categoryFilter || supplierFilter || activeFilter !== "true" ? "Adjust or clear the filters to see matching products." : "Add a product to get started."} />}
      {query.data && query.data.totalPages > 1 && <div className="pagination"><span>Page {page + 1} of {query.data.totalPages}</span><button className="icon-button" disabled={page === 0} onClick={() => setPage(page - 1)} aria-label="Previous page"><ChevronLeft size={17} /></button><button className="icon-button" disabled={page + 1 >= query.data.totalPages} onClick={() => setPage(page + 1)} aria-label="Next page"><ChevronRight size={17} /></button></div>}
    </section>
    {inventoryOnly && <section className="panel orders-panel"><div className="panel-heading"><div><h2>Recent stock movements</h2><p>Append-only history of receipts, sales, reservations, and adjustments</p></div></div>
      {movements.isPending ? <div className="table-loading">Loading stock history...</div> : movements.isError ? <ErrorState error={movements.error} retry={() => movements.refetch()} /> : movements.data.content.length ? <div className="table-scroll"><table><thead><tr><th>PRODUCT</th><th>TYPE</th><th>QUANTITY</th><th>REASON</th><th>ACTOR</th><th>DATE</th></tr></thead><tbody>{movements.data.content.map((movement) => <tr key={movement.id}><td>{movement.productName} <span className="muted-inline">{movement.sku}</span></td><td><StatusBadge status={movement.type} /></td><td>{movement.quantity}</td><td>{movement.reason}</td><td>{movement.actorName}</td><td>{new Date(movement.createdAt).toLocaleString()}</td></tr>)}</tbody></table></div> : <EmptyState title="No stock movements" detail="Inventory activity will be recorded here." />}</section>}
  </>;
}

function OrdersPage({ purchases = false }: { purchases?: boolean }) {
  const path = purchases ? "/purchase-orders" : "/sales-orders";
  const [creating, setCreating] = useState(false);
  const [purchaseLineCount, setPurchaseLineCount] = useState(1);
  const [salesLineCount, setSalesLineCount] = useState(1);
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState("");
  const [page, setPage] = useState(0);
  const [editingOrder, setEditingOrder] = useState<OrderSummary | null>(null);
  const [selectedOrderId, setSelectedOrderId] = useState<number | null>(null);
  const [formError, setFormError] = useState("");
  const queryClient = useQueryClient();
  const query = useQuery({
    queryKey: [path, search, statusFilter, page],
    queryFn: async () => (await api.get<Page<OrderSummary>>(path, { params: { page, size: 20, sort: "createdAt,desc", search: search || undefined, status: statusFilter || undefined } })).data,
  });
  const orderDetail = useQuery({
    queryKey: ["purchase-detail", selectedOrderId],
    enabled: purchases && selectedOrderId !== null,
    queryFn: async () => {
      const [order, receipts, returns] = await Promise.all([
        api.get<OrderSummary>(`${path}/${selectedOrderId}`),
        api.get<Array<{ id: number; productName: string; quantity: number; actorName: string; receivedAt: string }>>(`${path}/${selectedOrderId}/receipts`),
        api.get<Array<{ itemId: number; productName: string; quantity: number; reason: string; returnedAt: string }>>(`${path}/${selectedOrderId}/returns`),
      ]);
      return { order: order.data, receipts: receipts.data, returns: returns.data };
    },
  });
  const salesDetail = useQuery({
    queryKey: ["sales-detail", selectedOrderId],
    enabled: !purchases && selectedOrderId !== null,
    queryFn: async () => {
      const [order, history, fulfillments, returns] = await Promise.all([
        api.get<OrderSummary>(`${path}/${selectedOrderId}`),
        api.get<Array<{ id: number; fromStatus?: string; toStatus: string; notes?: string; actorName: string; changedAt: string }>>(`${path}/${selectedOrderId}/history`),
        api.get<Array<{ id: number; itemId: number; productName: string; quantity: number; actorName: string; fulfilledAt: string }>>(`${path}/${selectedOrderId}/fulfillments`),
        api.get<Array<{ id: number; itemId: number; productName: string; quantity: number; condition: string; reason: string; returnedAt: string }>>(`${path}/${selectedOrderId}/returns`),
      ]);
      return { order: order.data, history: history.data, fulfillments: fulfillments.data, returns: returns.data };
    },
  });
  const contacts = useQuery({
    queryKey: [purchases ? "suppliers" : "customers", "order-form"],
    queryFn: async () => (await api.get<Page<Supplier | Customer>>(purchases ? "/suppliers" : "/customers", { params: { page: 0, size: 100, active: true } })).data,
    enabled: creating,
  });
  const products = useQuery({
    queryKey: ["products", "order-form"],
    queryFn: async () => (await api.get<Page<Product>>("/products", { params: { page: 0, size: 100, sort: "name,asc" } })).data,
    enabled: creating,
  });
  const createOrder = useMutation({
    mutationFn: async (form: FormData) => {
      const productIds = form.getAll("productId").map(Number);
      const quantities = form.getAll("quantity").map(Number);
      const unitCosts = form.getAll("unitCost").map(Number);
      const payload = purchases
        ? { supplierId: Number(form.get("contactId")), expectedDeliveryDate: form.get("expectedDeliveryDate") || null, notes: String(form.get("notes") ?? ""), taxAmount: Number(form.get("taxAmount") || 0), discountAmount: Number(form.get("discountAmount") || 0), items: productIds.map((productId, index) => ({ productId, quantity: quantities[index], unitCost: unitCosts[index] })) }
        : { customerId: Number(form.get("contactId")), taxAmount: Number(form.get("taxAmount") || 0), discountAmount: Number(form.get("discountAmount") || 0), items: productIds.map((productId, index) => ({ productId, quantity: quantities[index] })) };
      return editingOrder ? api.put(`${path}/${editingOrder.id}`, payload) : api.post(path, payload);
    },
    onSuccess: () => { setCreating(false); setEditingOrder(null); setFormError(""); void queryClient.invalidateQueries({ queryKey: [path] }); },
    onError: (reason) => setFormError(getErrorMessage(reason)),
  });
  const action = useMutation({
    mutationFn: async ({ order, operation }: { order: OrderSummary; operation: string }) => {
      if (purchases && operation === "receive") {
        const items = (order.items ?? []).filter((item) => item.quantity > item.receivedQuantity)
          .map((item) => ({ itemId: item.itemId, quantity: item.quantity - item.receivedQuantity }));
        return api.post(`${path}/${order.id}/receipts`, { items });
      }
      return api.post(`${path}/${order.id}/${operation}`);
    },
    onSuccess: () => { void queryClient.invalidateQueries({ queryKey: [path] }); void queryClient.invalidateQueries({ queryKey: ["dashboard"] }); void queryClient.invalidateQueries({ queryKey: ["purchase-detail"] }); void queryClient.invalidateQueries({ queryKey: ["sales-detail"] }); },
    onError: (reason) => setFormError(getErrorMessage(reason)),
  });
  return <>
    <PageHeader eyebrow={purchases ? "PROCUREMENT" : "ORDER MANAGEMENT"} title={purchases ? "Purchase orders" : "Sales orders"} description={purchases ? "Track supplier orders from draft through receipt." : "Follow customer orders from confirmation to fulfilment."}
      action={(purchases ? hasRole("ADMIN", "MANAGER") : hasRole("ADMIN", "MANAGER", "SALES_STAFF")) ? <button className="button button-primary" onClick={() => { setEditingOrder(null); setPurchaseLineCount(1); setSalesLineCount(1); setCreating(!creating); setFormError(""); }}><Plus size={16} /> Create order</button> : undefined} />
    {creating && <form className="panel product-form" onSubmit={(event) => { event.preventDefault(); createOrder.mutate(new FormData(event.currentTarget)); }}>
      <div className="panel-heading"><div><h2>{editingOrder ? `Edit draft ${purchases ? "purchase" : "sales"} order` : `New ${purchases ? "purchase" : "sales"} order`}</h2><p>Prices and totals are validated or calculated by the server.</p></div><button type="button" className="icon-button" aria-label="Close form" onClick={() => { setCreating(false); setEditingOrder(null); }}><X size={18} /></button></div>
      <div className="form-grid">
        <label className="field-label">{purchases ? "Supplier" : "Customer"}<select name="contactId" required defaultValue={editingOrder ? (purchases ? editingOrder.supplierId : editingOrder.customerId) ?? "" : ""}><option value="" disabled>Select {purchases ? "supplier" : "customer"}</option>{(contacts.data?.content ?? []).map((contact) => <option key={contact.id} value={contact.id}>{contact.name}</option>)}</select></label>
        {purchases ? Array.from({ length: purchaseLineCount }, (_, index) => { const row = editingOrder?.items?.[index]; return <Fragment key={index}><label className="field-label">Product {index + 1}<select name="productId" required defaultValue={row?.productId ?? ""}><option value="" disabled>Select product</option>{(products.data?.content ?? []).map((product) => <option key={product.id} value={product.id}>{product.name} · {product.sku}</option>)}</select></label><label className="field-label">Quantity<input name="quantity" type="number" min="1" defaultValue={row?.quantity ?? 1} required /></label><label className="field-label">Unit cost<input name="unitCost" type="number" min="0.01" step="0.01" defaultValue={row?.unitPrice ?? ""} required /></label></Fragment>; })
          : Array.from({ length: salesLineCount }, (_, index) => { const row = editingOrder?.items?.[index]; return <Fragment key={index}><label className="field-label">Product {index + 1}<select name="productId" required defaultValue={row?.productId ?? ""}><option value="" disabled>Select product</option>{(products.data?.content ?? []).filter((product) => product.active).map((product) => <option key={product.id} value={product.id}>{product.name} · {product.sku} · {product.quantityOnHand - product.quantityReserved} available · {money(product.sellingPrice)}</option>)}</select></label><label className="field-label">Quantity<input name="quantity" type="number" min="1" defaultValue={row?.quantity ?? 1} required /></label></Fragment>; })}
        <label className="field-label">Tax amount<input name="taxAmount" type="number" min="0" step="0.01" defaultValue={editingOrder?.taxAmount ?? 0} /></label><label className="field-label">Discount amount<input name="discountAmount" type="number" min="0" step="0.01" defaultValue={editingOrder?.discountAmount ?? 0} /></label>
        {purchases && <><label className="field-label">Expected delivery<input name="expectedDeliveryDate" type="date" defaultValue={editingOrder?.expectedDeliveryDate ?? ""} /></label><label className="field-label full-field">Notes<input name="notes" maxLength={1000} defaultValue={editingOrder?.notes ?? ""} /></label></>}
      </div>
      <button type="button" className="button button-secondary" onClick={() => purchases ? setPurchaseLineCount((count) => count + 1) : setSalesLineCount((count) => count + 1)}><Plus size={15} /> Add product line</button>
      {formError && <div role="alert" className="inline-error"><AlertTriangle size={15} />{formError}</div>}
      <div className="form-actions"><button type="button" className="button button-secondary" onClick={() => { setCreating(false); setEditingOrder(null); }}>Cancel</button><button className="button button-primary" disabled={createOrder.isPending}>{createOrder.isPending ? "Saving..." : editingOrder ? "Save draft" : "Create draft"}</button></div>
    </form>}
    {formError && !creating && <div role="alert" className="inline-error order-error"><AlertTriangle size={15} />{formError}<button className="icon-button" aria-label="Dismiss error" onClick={() => setFormError("")}><X size={14} /></button></div>}
    <div className="panel data-toolbar"><label className="table-search"><Search size={16} /><input aria-label={`Search ${purchases ? "purchase" : "sales"} orders`} value={search} onChange={(event) => { setPage(0); setSearch(event.target.value); }} placeholder="Search by order number or contact" /></label><label className="filter-control">Status<select aria-label={`Filter ${purchases ? "purchase" : "sales"} order status`} value={statusFilter} onChange={(event) => { setPage(0); setStatusFilter(event.target.value); }}><option value="">All statuses</option>{(purchases ? ["DRAFT", "SUBMITTED", "PENDING", "APPROVED", "PARTIALLY_RECEIVED", "RECEIVED", "CANCELLED"] : ["DRAFT", "PENDING", "CONFIRMED", "PROCESSING", "PARTIALLY_FULFILLED", "FULFILLED", "CANCELLED"]).map((status) => <option key={status} value={status}>{status.replaceAll("_", " ")}</option>)}</select></label></div>
    <section className="panel data-panel">{query.isPending ? <div className="table-loading">Loading orders...</div> : query.isError ? <ErrorState error={query.error} retry={() => query.refetch()} /> : query.data.content.length ? <div className="table-scroll"><table><thead><tr><th>ORDER</th><th>{purchases ? "SUPPLIER" : "CUSTOMER"}</th><th>CREATED</th><th>STATUS</th><th className="numeric">TOTAL</th><th>ACTIONS</th></tr></thead><tbody>
      {query.data.content.map((order) => <tr key={order.id}><td><strong className="order-number">{order.orderNumber}</strong></td><td>{order.supplierName ?? order.customerName ?? "—"}</td><td>{new Date(order.createdAt).toLocaleDateString()}</td><td><StatusBadge status={order.status} /></td><td className="numeric">{money(order.total)}</td><td><div className="row-actions">
        <button className="text-action" onClick={() => setSelectedOrderId(order.id)}>Details</button>
        {purchases && hasRole("ADMIN", "MANAGER") && order.status === "DRAFT" && <><button className="text-action" onClick={() => { setEditingOrder(order); setPurchaseLineCount(order.items?.length ?? 1); setCreating(true); }}>Edit</button><button className="text-action" disabled={action.isPending} onClick={() => action.mutate({ order, operation: "submit" })}>Submit for approval</button></>}
        {purchases && hasRole("ADMIN", "MANAGER") && ["PENDING", "SUBMITTED"].includes(order.status) && <button className="text-action" disabled={action.isPending} onClick={() => action.mutate({ order, operation: "approve" })}>Approve</button>}
        {purchases && hasRole("ADMIN", "MANAGER") && ["DRAFT", "PENDING", "SUBMITTED", "APPROVED"].includes(order.status) && <button className="text-action danger-action" disabled={action.isPending} onClick={() => { if (window.confirm(`Cancel purchase order ${order.orderNumber}?`)) action.mutate({ order, operation: "cancel" }); }}>Cancel</button>}
        {purchases && ["APPROVED", "PARTIALLY_RECEIVED"].includes(order.status) && <Link className="text-action" to="/goods-receiving">Receive</Link>}
        {!purchases && hasRole("ADMIN", "MANAGER", "SALES_STAFF") && order.status === "DRAFT" && <>
          <button className="text-action" onClick={() => { setEditingOrder(order); setSalesLineCount(order.items?.length ?? 1); setCreating(true); }}>Edit</button>
          <button className="text-action" disabled={action.isPending} onClick={() => action.mutate({ order, operation: "submit" })}>Submit for approval</button>
        </>}
        {!purchases && hasRole("ADMIN", "MANAGER") && order.status === "PENDING" && <button className="text-action" disabled={action.isPending} onClick={() => action.mutate({ order, operation: "confirm" })}>Approve</button>}
        {!purchases && hasRole("ADMIN", "MANAGER", "SALES_STAFF") && ["DRAFT", "PENDING", "CONFIRMED", "PROCESSING", "PARTIALLY_FULFILLED"].includes(order.status) && <button className="text-action danger-action" disabled={action.isPending} onClick={() => { if (window.confirm(`Cancel sales order ${order.orderNumber}?`)) action.mutate({ order, operation: "cancel" }); }}>Cancel</button>}
        {(!purchases && !["DRAFT", "PENDING", "CONFIRMED", "PROCESSING", "PARTIALLY_FULFILLED"].includes(order.status))
          || (purchases && !["DRAFT", "SUBMITTED", "PENDING", "PARTIALLY_RECEIVED", "CONFIRMED"].includes(order.status)) ? <span className="action-complete">—</span> : null}
      </div></td></tr>)}
    </tbody></table></div> : <EmptyState title="No orders found" detail={search || statusFilter ? "Clear or adjust the filters to find matching orders." : "Create an order to begin a purchase or sales workflow."} />}
      {query.data && query.data.totalPages > 1 && <div className="pagination"><span>Page {page + 1} of {query.data.totalPages}</span><button className="button button-secondary" disabled={page === 0} onClick={() => setPage((value) => Math.max(0, value - 1))}>Previous</button><button className="button button-secondary" disabled={page + 1 >= query.data.totalPages} onClick={() => setPage((value) => value + 1)}>Next</button></div>}
    </section>
    {purchases && selectedOrderId !== null && <section className="panel data-panel"><div className="panel-heading"><div><h2>Purchase order details</h2><p>Lines, receipt history, and supplier return history</p></div><button className="button button-secondary" onClick={() => setSelectedOrderId(null)}>Close</button></div>{orderDetail.isPending ? <div className="table-loading">Loading purchase order...</div> : orderDetail.isError ? <ErrorState error={orderDetail.error} retry={() => orderDetail.refetch()} /> : <><h3>{orderDetail.data.order.orderNumber} · {orderDetail.data.order.supplierName}</h3><p><StatusBadge status={orderDetail.data.order.status} /> · Total {money(orderDetail.data.order.total)}</p><h4>Items</h4><div className="table-scroll"><table><thead><tr><th>Product</th><th>Ordered</th><th>Received</th><th>Unit cost</th></tr></thead><tbody>{(orderDetail.data.order.items ?? []).map((item) => <tr key={item.itemId}><td>{item.productName}</td><td>{item.quantity}</td><td>{item.receivedQuantity}</td><td>{money(item.unitPrice)}</td></tr>)}</tbody></table></div><h4>Receiving history</h4>{orderDetail.data.receipts.length ? <ul>{orderDetail.data.receipts.map((r) => <li key={r.id}>{r.productName}: {r.quantity} units · {r.actorName} · {new Date(r.receivedAt).toLocaleString()}</li>)}</ul> : <p className="muted-inline">No goods received.</p>}<h4>Supplier returns</h4>{orderDetail.data.returns.length ? <ul>{orderDetail.data.returns.map((r, i) => <li key={`${r.itemId}-${r.returnedAt}-${i}`}>{r.productName}: {r.quantity} units · {r.reason} · {new Date(r.returnedAt).toLocaleString()}</li>)}</ul> : <p className="muted-inline">No returns recorded.</p>}</>}</section>}
    {!purchases && selectedOrderId !== null && <SalesOrderDetails orderId={selectedOrderId} data={salesDetail.data} isPending={salesDetail.isPending} error={salesDetail.error} retry={() => salesDetail.refetch()} onClose={() => setSelectedOrderId(null)} />}
  </>;
}

type SalesDetailData = {
  order: OrderSummary;
  history: Array<{ id: number; fromStatus?: string; toStatus: string; notes?: string; actorName: string; changedAt: string }>;
  fulfillments: Array<{ id: number; itemId: number; productName: string; quantity: number; actorName: string; fulfilledAt: string }>;
  returns: Array<{ id: number; itemId: number; productName: string; quantity: number; condition: string; reason: string; returnedAt: string }>;
};

function SalesOrderDetails({ orderId, data, isPending, error, retry, onClose }: {
  orderId: number;
  data?: SalesDetailData;
  isPending: boolean;
  error: unknown;
  retry: () => void;
  onClose: () => void;
}) {
  const client = useQueryClient();
  const [formError, setFormError] = useState("");
  const returnMutation = useMutation({
    mutationFn: async (form: FormData) => api.post(`/sales-orders/${orderId}/returns`, {
      itemId: Number(form.get("itemId")),
      quantity: Number(form.get("quantity")),
      condition: form.get("condition"),
      reason: form.get("reason"),
    }),
    onSuccess: () => {
      setFormError("");
      void client.invalidateQueries({ queryKey: ["sales-detail", orderId] });
      void client.invalidateQueries({ queryKey: ["products"] });
      void client.invalidateQueries({ queryKey: ["dashboard"] });
    },
    onError: (reason) => setFormError(getErrorMessage(reason)),
  });
  return <section className="panel data-panel">
    <div className="panel-heading"><div><h2>Sales order details</h2><p>Status timeline, fulfillment and return history</p></div><button className="button button-secondary" onClick={onClose}>Close</button></div>
    {isPending ? <div className="table-loading">Loading sales order...</div> : error ? <ErrorState error={error} retry={retry} /> : data && <>
      <h3>{data.order.orderNumber} · {data.order.customerName}</h3>
      <p><StatusBadge status={data.order.status} /> · Total {money(data.order.total)}</p>
      <div className="table-scroll"><table><thead><tr><th>PRODUCT</th><th>ORDERED</th><th>FULFILLED</th><th>UNIT PRICE</th></tr></thead><tbody>
        {(data.order.items ?? []).map((item) => <tr key={item.itemId}><td>{item.productName}</td><td>{item.quantity}</td><td>{item.fulfilledQuantity ?? 0}</td><td>{money(item.unitPrice)}</td></tr>)}
      </tbody></table></div>
      <h4>Status history</h4>{data.history.length ? <ol>{data.history.map((item) => <li key={item.id}>{item.fromStatus ? `${item.fromStatus} → ` : ""}{item.toStatus} · {item.actorName} · {new Date(item.changedAt).toLocaleString()}{item.notes ? ` · ${item.notes}` : ""}</li>)}</ol> : <p className="muted-inline">No status changes recorded.</p>}
      <h4>Fulfillments</h4>{data.fulfillments.length ? <ul>{data.fulfillments.map((item) => <li key={item.id}>{item.productName}: {item.quantity} units · {item.actorName} · {new Date(item.fulfilledAt).toLocaleString()}</li>)}</ul> : <p className="muted-inline">No quantities fulfilled.</p>}
      <h4>Customer returns</h4>{data.returns.length ? <ul>{data.returns.map((item) => <li key={item.id}>{item.productName}: {item.quantity} · {item.condition} · {item.reason} · {new Date(item.returnedAt).toLocaleString()}</li>)}</ul> : <p className="muted-inline">No returns recorded.</p>}
      {hasRole("ADMIN", "MANAGER", "SALES_STAFF") && (data.order.items ?? []).some((item) => (item.fulfilledQuantity ?? 0) > data.returns.filter((r) => r.itemId === item.itemId).reduce((sum, r) => sum + r.quantity, 0)) &&
        <form className="panel product-form" onSubmit={(event) => { event.preventDefault(); returnMutation.mutate(new FormData(event.currentTarget)); }}>
          <div className="panel-heading"><div><h4>Record customer return</h4><p>Only sellable returns are added back to available stock.</p></div></div>
          <div className="form-grid">
            <label className="field-label">Fulfilled product<select name="itemId" required>{(data.order.items ?? []).filter((item) => (item.fulfilledQuantity ?? 0) > data.returns.filter((r) => r.itemId === item.itemId).reduce((sum, r) => sum + r.quantity, 0)).map((item) => <option key={item.itemId} value={item.itemId}>{item.productName} · returnable {(item.fulfilledQuantity ?? 0) - data.returns.filter((r) => r.itemId === item.itemId).reduce((sum, r) => sum + r.quantity, 0)}</option>)}</select></label>
            <label className="field-label">Quantity<input name="quantity" type="number" min="1" required /></label>
            <label className="field-label">Condition<select name="condition" required><option value="SELLABLE">Sellable — restock</option><option value="DAMAGED">Damaged — do not restock</option></select></label>
            <label className="field-label">Reason<input name="reason" maxLength={500} required /></label>
          </div>
          {formError && <div role="alert" className="inline-error">{formError}</div>}
          <div className="form-actions"><button className="button button-primary" disabled={returnMutation.isPending}>Record return</button></div>
        </form>}
    </>}
  </section>;
}

type PurchaseOrderDetail = { id: number; orderNumber: string; supplierName?: string; status: string; items?: Array<{ itemId: number; productId: number; productName: string; quantity: number; receivedQuantity: number }> };

function GoodsReceivingPage() {
  const client = useQueryClient();
  const [error, setError] = useState("");
  const orders = useQuery({ queryKey: ["receiving-orders"], queryFn: async () => (await api.get<Page<PurchaseOrderDetail>>("/receiving-orders", { params: { page: 0, size: 100, sort: "createdAt,desc" } })).data });
  const receive = useMutation({ mutationFn: async ({ order, form }: { order: PurchaseOrderDetail; form: FormData }) => {
    const items = (order.items ?? []).map((item) => ({ itemId: item.itemId, quantity: Number(form.get(`qty-${item.itemId}`) ?? 0) })).filter((item) => item.quantity > 0);
    if (!items.length) throw new Error("Enter at least one received quantity.");
    return api.post(`/purchase-orders/${order.id}/receipts`, { items });
  }, onSuccess: () => { setError(""); void client.invalidateQueries({ queryKey: ["receiving-orders"] }); void client.invalidateQueries({ queryKey: ["dashboard"] }); }, onError: (e) => setError(getErrorMessage(e)) });
  const eligible = (orders.data?.content ?? []).filter((o) => ["APPROVED", "PARTIALLY_RECEIVED"].includes(o.status));
  return <div className="page-stack"><PageHeader eyebrow="PROCUREMENT" title="Goods receiving" description="Record partial or complete deliveries against approved purchase orders." />{error && <div role="alert" className="inline-error">{error}</div>}{orders.isPending ? <div className="table-loading">Loading approved orders...</div> : orders.isError ? <ErrorState error={orders.error} retry={() => orders.refetch()} /> : eligible.length ? eligible.map((order) => <form className="panel product-form" key={order.id} onSubmit={(e) => { e.preventDefault(); receive.mutate({ order, form: new FormData(e.currentTarget) }); }}><div className="panel-heading"><div><h2>{order.orderNumber} · {order.supplierName}</h2><p>{order.status} · Outstanding items below</p></div></div><div className="table-scroll"><table><thead><tr><th>Product</th><th>Ordered</th><th>Received</th><th>Receive now</th></tr></thead><tbody>{(order.items ?? []).filter((i) => i.quantity > i.receivedQuantity).map((item) => <tr key={item.itemId}><td>{item.productName}</td><td>{item.quantity}</td><td>{item.receivedQuantity}</td><td><input aria-label={`Receive ${item.productName}`} name={`qty-${item.itemId}`} type="number" min="0" max={item.quantity - item.receivedQuantity} defaultValue="0" /></td></tr>)}</tbody></table></div><div className="form-actions"><button className="button button-primary" disabled={receive.isPending}>Record receipt</button></div></form>) : <EmptyState title="Nothing awaiting receipt" detail="Approved purchase orders will appear here." />}</div>;
}

function SupplierReturnsPage() {
  const client = useQueryClient(); const [error, setError] = useState("");
  const orders = useQuery({ queryKey: ["supplier-return-orders"], queryFn: async () => (await api.get<Page<PurchaseOrderDetail>>("/receiving-orders", { params: { page: 0, size: 100, sort: "createdAt,desc" } })).data });
  const history = useQuery({ queryKey: ["supplier-returns"], queryFn: async () => (await api.get<Page<{ orderId: number; productName: string; quantity: number; reason: string; returnedAt: string }>>("/supplier-returns", { params: { page: 0, size: 25, sort: "returnedAt,desc" } })).data });
  const record = useMutation({ mutationFn: async (form: FormData) => api.post(`/purchase-orders/${Number(form.get("orderId"))}/returns`, { itemId: Number(form.get("itemId")), quantity: Number(form.get("quantity")), reason: form.get("reason") }), onSuccess: () => { setError(""); void client.invalidateQueries({ queryKey: ["supplier-return-orders"] }); void client.invalidateQueries({ queryKey: ["supplier-returns"] }); void client.invalidateQueries({ queryKey: ["stock-movements"] }); }, onError: (e) => setError(getErrorMessage(e)) });
  const received = (orders.data?.content ?? []).filter((o) => (o.items ?? []).some((i) => i.receivedQuantity > 0));
  return <div className="page-stack"><PageHeader eyebrow="PROCUREMENT" title="Supplier returns" description="Record damaged or incorrect goods against previously received purchase lines." />{error && <div role="alert" className="inline-error">{error}</div>}<form className="panel product-form" onSubmit={(e) => { e.preventDefault(); record.mutate(new FormData(e.currentTarget)); }}><div className="form-grid"><label className="field-label">Purchase order<select name="orderId" required>{received.map((o) => <option key={o.id} value={o.id}>{o.orderNumber} · {o.supplierName}</option>)}</select></label><label className="field-label">Received product line<select name="itemId" required>{received.flatMap((o) => (o.items ?? []).filter((i) => i.receivedQuantity > 0).map((i) => <option key={i.itemId} value={i.itemId}>{i.productName} · {o.orderNumber} · max {i.receivedQuantity}</option>))}</select></label><label className="field-label">Quantity<input name="quantity" type="number" min="1" required /></label><label className="field-label">Reason<input name="reason" maxLength={500} required /></label></div><div className="form-actions"><button className="button button-primary" disabled={record.isPending}>Record supplier return</button></div></form><section className="panel data-panel"><div className="panel-heading"><div><h2>Return history</h2><p>Recorded supplier return activity</p></div></div>{history.isPending ? <div className="table-loading">Loading return history...</div> : history.isError ? <ErrorState error={history.error} retry={() => history.refetch()} /> : history.data.content.length ? <div className="table-scroll"><table><thead><tr><th>ORDER ID</th><th>PRODUCT</th><th>QUANTITY</th><th>REASON</th><th>RETURNED</th></tr></thead><tbody>{history.data.content.map((r, i) => <tr key={`${r.orderId}-${r.returnedAt}-${i}`}><td>{r.orderId}</td><td>{r.productName}</td><td>{r.quantity}</td><td>{r.reason}</td><td>{new Date(r.returnedAt).toLocaleString()}</td></tr>)}</tbody></table></div> : <EmptyState title="No supplier returns" detail="Recorded returns will appear here." />}</section></div>;
}

function PurchaseAnalyticsPage() {
  const query = useQuery({ queryKey: ["purchase-analytics"], queryFn: async () => (await api.get<Pick<DashboardData, "purchaseTotal" | "pendingPurchaseValue" | "pendingPurchases" | "purchaseSeries">>("/reports/dashboard")).data });
  return <div className="page-stack"><PageHeader eyebrow="PROCUREMENT" title="Purchase analytics" description="Purchase spend and order summaries from the current StockPilot database." />{query.isPending ? <div className="table-loading">Loading purchase analytics...</div> : query.isError ? <ErrorState error={query.error} retry={() => query.refetch()} /> : <><div className="metrics-grid"><MetricCard title="Received purchase value" value={money(query.data.purchaseTotal)} note="Goods received to date" icon={CreditCard} tone="violet" /><MetricCard title="Pending purchase value" value={money(query.data.pendingPurchaseValue ?? 0)} note="Outstanding value on open orders" icon={ShoppingCart} tone="amber" /><MetricCard title="Open purchase orders" value={String(query.data.pendingPurchases)} note="Awaiting receipt" icon={ShoppingCart} tone="slate" /></div><section className="panel"><div className="panel-heading"><div><h2>Purchase trend</h2><p>Received purchase value by period</p></div></div>{query.data.purchaseSeries.length ? <div className="compact-bars" aria-label="Purchase trend chart">{query.data.purchaseSeries.map((p) => <div key={p.label}><span>{money(p.amount)}</span><i style={{ height: `${Math.max(8, p.amount / Math.max(...query.data.purchaseSeries.map((x) => x.amount), 1) * 100)}%` }} /><small>{p.label}</small></div>)}</div> : <EmptyState title="No purchase activity" detail="Purchase values appear after orders are received." />}</section></>}</div>;
}

function SalesFulfillmentPage() {
  const client = useQueryClient();
  const [error, setError] = useState("");
  const queue = useQuery({
    queryKey: ["fulfillment-orders"],
    queryFn: async () => (await api.get<Page<FulfillmentOrder>>("/fulfillment-orders", {
      params: { page: 0, size: 100, sort: "createdAt,asc" },
    })).data,
  });
  const processOrder = useMutation({
    mutationFn: async (id: number) => api.post(`/sales-orders/${id}/process`),
    onSuccess: () => { setError(""); void client.invalidateQueries({ queryKey: ["fulfillment-orders"] }); },
    onError: (reason) => setError(getErrorMessage(reason)),
  });
  const fulfill = useMutation({
    mutationFn: async ({ order, form }: { order: FulfillmentOrder; form: FormData }) => {
      const items = order.items.map((item) => ({
        itemId: item.itemId,
        quantity: Number(form.get(`fulfill-${item.itemId}`) ?? 0),
      })).filter((item) => item.quantity > 0);
      if (!items.length) throw new Error("Enter at least one fulfillment quantity.");
      return api.post(`/sales-orders/${order.id}/fulfill`, { items });
    },
    onSuccess: () => {
      setError("");
      void client.invalidateQueries({ queryKey: ["fulfillment-orders"] });
      void client.invalidateQueries({ queryKey: ["sales-orders"] });
      void client.invalidateQueries({ queryKey: ["dashboard"] });
    },
    onError: (reason) => setError(getErrorMessage(reason)),
  });
  const orders = queue.data?.content ?? [];
  return <div className="page-stack">
    <PageHeader eyebrow="ORDER OPERATIONS" title="Fulfillment queue" description="Fulfill only reserved quantities. Order and product records are updated transactionally." />
    {error && <div role="alert" className="inline-error">{error}</div>}
    {queue.isPending ? <div className="table-loading">Loading fulfillment queue...</div>
      : queue.isError ? <ErrorState error={queue.error} retry={() => queue.refetch()} />
        : orders.length ? orders.map((order) => <form className="panel product-form" key={order.id}
          onSubmit={(event) => { event.preventDefault(); fulfill.mutate({ order, form: new FormData(event.currentTarget) }); }}>
          <div className="panel-heading"><div><h2>{order.orderNumber} · {order.customerName}</h2><p><StatusBadge status={order.status} /></p></div>
            {order.status === "CONFIRMED" && <button type="button" className="button button-secondary" disabled={processOrder.isPending} onClick={() => processOrder.mutate(order.id)}>Start processing</button>}
          </div>
          <div className="table-scroll"><table><thead><tr><th>PRODUCT</th><th>ORDERED</th><th>FULFILLED</th><th>AVAILABLE TO FULFILL</th><th>FULFILL NOW</th></tr></thead>
            <tbody>{order.items.filter((item) => item.quantity > item.fulfilledQuantity).map((item) => <tr key={item.itemId}>
              <td>{item.productName}<span className="muted-inline"> {item.sku}</span></td><td>{item.quantity}</td><td>{item.fulfilledQuantity}</td>
              <td>{item.quantity - item.fulfilledQuantity}</td><td><input aria-label={`Fulfill ${item.productName}`} name={`fulfill-${item.itemId}`} type="number" min="0" max={item.quantity - item.fulfilledQuantity} defaultValue="0" /></td>
            </tr>)}</tbody></table></div>
          <div className="form-actions"><button className="button button-primary" disabled={fulfill.isPending}>Record fulfillment</button></div>
        </form>) : <EmptyState title="No orders awaiting fulfillment" detail="Confirmed sales orders will appear here." />}
  </div>;
}

type SalesAnalytics = {
  totalRevenue: number;
  pendingOrders: number;
  activeOrders: number;
  fulfilledOrders: number;
  cancelledOrders: number;
  topProducts: Array<{ product: string; category: string; quantity: number; revenue: number }>;
  topCustomers: Array<{ customer: string; revenue: number }>;
  salesByCategory: Array<{ category: string; revenue: number }>;
  dailyTrend: Array<{ date: string; revenue: number }>;
};

function SalesAnalyticsPage() {
  const [period, setPeriod] = useState("DAY");
  const [exportError, setExportError] = useState("");
  const query = useQuery({
    queryKey: ["sales-analytics", period],
    queryFn: async () => (await api.get<SalesAnalytics>("/reports/sales-analytics", { params: { days: 30, period } })).data,
  });
  const exportReport = useMutation({
    mutationFn: async () => (await api.get<Blob>("/reports/sales-analytics/export", {
      params: { days: 30, period }, responseType: "blob",
    })).data,
    onSuccess: (blob) => {
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = `sales-analytics-${period.toLowerCase()}.csv`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      setExportError("");
    },
    onError: (reason) => setExportError(getErrorMessage(reason)),
  });
  const data = query.data;
  const peak = Math.max(...(data?.dailyTrend ?? []).map((point) => point.revenue), 1);
  return <div className="page-stack">
    <PageHeader eyebrow="SALES PERFORMANCE" title="Sales analytics" description="Revenue and product performance reflect fulfilled quantities net of recorded customer returns." />
    {query.isPending ? <div className="metric-grid">{Array.from({ length: 4 }, (_, index) => <div className="metric-skeleton" key={index} />)}</div>
      : query.isError ? <ErrorState error={query.error} retry={() => query.refetch()} />
        : data && <>
          <div className="metrics-grid">
            <MetricCard title="Net sales revenue" value={money(data.totalRevenue)} note="Fulfilled sales less returns" icon={CreditCard} tone="violet" />
            <MetricCard title="Pending orders" value={String(data.pendingOrders)} note="Draft and awaiting approval" icon={ShoppingCart} tone="amber" />
            <MetricCard title="Active fulfillment" value={String(data.activeOrders)} note="Confirmed, processing or partial" icon={PackageCheck} tone="blue" />
            <MetricCard title="Fulfilled orders" value={String(data.fulfilledOrders)} note={`${data.cancelledOrders} cancelled`} icon={ShoppingBag} tone="slate" />
          </div>
          <section className="panel"><div className="panel-heading"><div><h2>Sales trend</h2><p>Last 30 days · UTC order dates</p></div><div className="form-actions"><label className="filter-control">Group by<select aria-label="Sales trend period" value={period} onChange={(event) => setPeriod(event.target.value)}><option value="DAY">Day</option><option value="WEEK">Week</option><option value="MONTH">Month</option></select></label><button className="button button-secondary" type="button" disabled={exportReport.isPending} onClick={() => exportReport.mutate()}>{exportReport.isPending ? "Preparing..." : "Download CSV"}</button></div></div>
            {exportError && <div role="alert" className="inline-error">{exportError}</div>}
            {data.dailyTrend.some((point) => point.revenue > 0) ? <div className="compact-bars">{data.dailyTrend.map((point) => <div key={point.date} title={`${point.date}: ${money(point.revenue)}`}><span>{money(point.revenue)}</span><i style={{ height: `${Math.max(4, point.revenue / peak * 100)}%` }} /><small>{point.date.slice(5)}</small></div>)}</div>
              : <EmptyState title="No completed sales activity" detail="Trend data will appear when order quantities are fulfilled." />}
          </section>
          <div className="panel-grid">
            <section className="panel data-panel"><div className="panel-heading"><div><h2>Top-selling products</h2><p>Net fulfilled units after returns</p></div></div>
              {data.topProducts.length ? <div className="table-scroll"><table><thead><tr><th>PRODUCT</th><th>CATEGORY</th><th>UNITS</th><th className="numeric">REVENUE</th></tr></thead><tbody>{data.topProducts.map((item) => <tr key={item.product}><td>{item.product}</td><td>{item.category}</td><td>{item.quantity}</td><td className="numeric">{money(item.revenue)}</td></tr>)}</tbody></table></div> : <EmptyState title="No product sales" detail="Product sales will be listed here." />}
            </section>
            <section className="panel data-panel"><div className="panel-heading"><div><h2>Best customers</h2><p>Net sales value by customer</p></div></div>
              {data.topCustomers.length ? <div className="table-scroll"><table><thead><tr><th>CUSTOMER</th><th className="numeric">REVENUE</th></tr></thead><tbody>{data.topCustomers.map((item) => <tr key={item.customer}><td>{item.customer}</td><td className="numeric">{money(item.revenue)}</td></tr>)}</tbody></table></div> : <EmptyState title="No customer sales" detail="Customer sales will be listed here." />}
            </section>
          </div>
          <section className="panel data-panel"><div className="panel-heading"><div><h2>Sales by category</h2><p>Net revenue grouped by product category</p></div></div>
            {data.salesByCategory.length ? <div className="table-scroll"><table><thead><tr><th>CATEGORY</th><th className="numeric">REVENUE</th></tr></thead><tbody>{data.salesByCategory.map((item) => <tr key={item.category}><td>{item.category}</td><td className="numeric">{money(item.revenue)}</td></tr>)}</tbody></table></div> : <EmptyState title="No category sales" detail="Category summaries will appear after fulfilled sales." />}
          </section>
        </>}
  </div>;
}

function InvoicePage() {
  const [creating, setCreating] = useState(false);
  const [errorMessage, setErrorMessage] = useState("");
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState("");
  const queryClient = useQueryClient();
  const query = useQuery({
    queryKey: ["invoices", search, status],
    queryFn: async () => (await api.get<Page<Invoice>>("/invoices", { params: {
      page: 0, size: 25, sort: "issuedAt,desc", search: search || undefined, status: status || undefined,
    } })).data,
  });
  const detail = useQuery({
    queryKey: ["invoice", selectedId],
    queryFn: async () => (await api.get<Invoice>(`/invoices/${selectedId}`)).data,
    enabled: selectedId !== null,
  });
  const fulfilledOrders = useQuery({
    queryKey: ["fulfilled-sales-orders"],
    queryFn: async () => (await api.get<Page<OrderSummary>>("/sales-orders", { params: { page: 0, size: 100, sort: "createdAt,desc" } })).data,
    enabled: creating,
  });
  const create = useMutation({
    mutationFn: async (orderId: number) => (await api.post<Invoice>("/invoices", null, { params: { orderId } })).data,
    onSuccess: (invoice) => { setCreating(false); setSelectedId(invoice.id); setErrorMessage(""); void queryClient.invalidateQueries({ queryKey: ["invoices"] }); },
    onError: (reason) => setErrorMessage(getErrorMessage(reason)),
  });
  const issue = useMutation({
    mutationFn: async (dueDate: string) => api.post<Invoice>(`/invoices/${selectedId}/issue`, { dueDate: dueDate || null }),
    onSuccess: () => { setErrorMessage(""); void queryClient.invalidateQueries({ queryKey: ["invoice", selectedId] }); void queryClient.invalidateQueries({ queryKey: ["invoices"] }); },
    onError: (reason) => setErrorMessage(getErrorMessage(reason)),
  });
  const payment = useMutation({
    mutationFn: async (form: { amount: number; method: string; reference: string }) => api.post(`/invoices/${selectedId}/payments`, {
      ...form, idempotencyKey: crypto.randomUUID(),
    }),
    onSuccess: () => { setErrorMessage(""); void queryClient.invalidateQueries({ queryKey: ["invoice", selectedId] }); void queryClient.invalidateQueries({ queryKey: ["invoices"] }); },
    onError: (reason) => setErrorMessage(getErrorMessage(reason)),
  });
  const reversePayment = useMutation({
    mutationFn: async ({ paymentId, reason }: { paymentId: number; reason: string }) =>
      api.post(`/invoices/${selectedId}/payments/${paymentId}/reverse`, { reason }),
    onSuccess: () => { setErrorMessage(""); void queryClient.invalidateQueries({ queryKey: ["invoice", selectedId] }); void queryClient.invalidateQueries({ queryKey: ["invoices"] }); },
    onError: (reason) => setErrorMessage(getErrorMessage(reason)),
  });
  const cancelInvoice = useMutation({
    mutationFn: async () => api.post(`/invoices/${selectedId}/cancel`),
    onSuccess: () => { setErrorMessage(""); void queryClient.invalidateQueries({ queryKey: ["invoice", selectedId] }); void queryClient.invalidateQueries({ queryKey: ["invoices"] }); },
    onError: (reason) => setErrorMessage(getErrorMessage(reason)),
  });
  async function download(invoice: Invoice) {
    try {
      const response = await api.get<Blob>(`/invoices/${invoice.id}/pdf`, { responseType: "blob" });
      const url = URL.createObjectURL(response.data);
      const anchor = document.createElement("a");
      anchor.href = url;
      anchor.download = `${invoice.invoiceNumber}.pdf`;
      anchor.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (reason) {
      setErrorMessage(getErrorMessage(reason));
    }
  }
  function submitPayment(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    payment.mutate({
      amount: Number(form.get("amount")),
      method: String(form.get("method")),
      reference: String(form.get("reference") || ""),
    });
  }
  return <>
    <PageHeader eyebrow="BILLING" title="Invoices & payments" description="Issue invoices from fulfilled orders, record payments, and track outstanding balances."
      action={hasRole("ADMIN", "MANAGER", "SALES_STAFF") ? <button className="button button-primary" onClick={() => setCreating(!creating)}><Plus size={16} /> Create invoice</button> : undefined} />
    {creating && <form className="panel product-form" onSubmit={(event) => { event.preventDefault(); create.mutate(Number(new FormData(event.currentTarget).get("orderId"))); }}>
      <div className="form-grid"><label className="field-label">Fulfilled sales order<select name="orderId" required defaultValue=""><option value="" disabled>Select an eligible order</option>{fulfilledOrders.data?.content.filter((order) => order.status === "FULFILLED").map((order) => <option key={order.id} value={order.id}>{order.orderNumber} · {order.customerName}</option>)}</select></label></div>
      {fulfilledOrders.data?.content.every((order) => order.status !== "FULFILLED") && <p className="muted-inline">There are no fulfilled sales orders available to invoice yet.</p>}
      <div className="form-actions"><button type="button" className="button button-secondary" onClick={() => setCreating(false)}>Cancel</button><button className="button button-primary" disabled={create.isPending || fulfilledOrders.isPending || !fulfilledOrders.data?.content.some((order) => order.status === "FULFILLED")}>{create.isPending ? "Creating..." : "Create draft"}</button></div>
    </form>}
    {errorMessage && <div role="alert" className="inline-error order-error"><AlertTriangle size={15} />{errorMessage}</div>}
    <section className="panel data-panel">
      <div className="panel-heading"><div><h2>Invoice ledger</h2><p>Search by invoice, order, or customer.</p></div></div>
      <div className="toolbar"><label className="search-field"><Search size={16} /><input aria-label="Search invoices" value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Search invoices" /></label>
        <select aria-label="Filter invoices by status" value={status} onChange={(event) => setStatus(event.target.value)}><option value="">All statuses</option>{["DRAFT", "ISSUED", "PARTIALLY_PAID", "PAID", "OVERDUE", "CANCELLED"].map((item) => <option key={item}>{item}</option>)}</select></div>
      {query.isPending ? <div className="table-loading">Loading invoices...</div> : query.isError ? <ErrorState error={query.error} retry={() => query.refetch()} /> : query.data.content.length ? <div className="table-scroll"><table><thead><tr><th>INVOICE</th><th>ORDER</th><th>CUSTOMER</th><th>STATUS</th><th>DUE</th><th className="numeric">TOTAL</th><th className="numeric">BALANCE</th><th>ACTION</th></tr></thead><tbody>{query.data.content.map((invoice) => <tr key={invoice.id}><td><button className="text-action order-number" onClick={() => setSelectedId(invoice.id)}>{invoice.invoiceNumber}</button></td><td>{invoice.orderNumber}</td><td>{invoice.customerName}</td><td><StatusBadge status={invoice.status} /></td><td>{invoice.dueDate || "—"}</td><td className="numeric">{money(invoice.total)}</td><td className="numeric">{money(invoice.balance)}</td><td><button className="text-action" onClick={() => void download(invoice)}>PDF</button></td></tr>)}</tbody></table></div> : <EmptyState title="No invoices found" detail="Create an invoice draft from a fulfilled sales order." />}
    </section>
    {selectedId !== null && <section className="panel data-panel">
      <div className="panel-heading"><div><h2>{detail.data?.invoiceNumber || "Invoice details"}</h2><p>Payment ledger and billing details</p></div><button className="icon-button" aria-label="Close invoice details" onClick={() => setSelectedId(null)}><X size={16} /></button></div>
      {detail.isPending ? <div className="table-loading">Loading invoice details...</div> : detail.isError ? <ErrorState error={detail.error} retry={() => detail.refetch()} /> : detail.data && <>
        <div className="metric-grid"><MetricCard title="Invoice total" value={money(detail.data.total)} note="Total billed" icon={CreditCard} tone="blue" /><MetricCard title="Paid" value={money(detail.data.amountPaid)} note="Recorded payments" icon={CreditCard} tone="green" /><MetricCard title="Outstanding" value={money(detail.data.balance)} note="Remaining balance" icon={CreditCard} tone="amber" /></div>
        <p><strong>{detail.data.customerName}</strong>{detail.data.customerEmail ? ` · ${detail.data.customerEmail}` : ""}<br />{detail.data.billingAddress || "No billing address on file"}</p>
        <div className="table-scroll"><table><thead><tr><th>ITEM</th><th>DESCRIPTION</th><th>QTY</th><th className="numeric">UNIT</th><th className="numeric">LINE TOTAL</th></tr></thead><tbody>{detail.data.items?.map((item) => <tr key={item.id}><td>{item.productName}</td><td>{item.productDescription || "—"}</td><td>{item.quantity}</td><td className="numeric">{money(item.unitPrice)}</td><td className="numeric">{money(item.lineTotal)}</td></tr>)}</tbody></table></div>
        <div className="form-actions"><StatusBadge status={detail.data.status} />{detail.data.status === "DRAFT" && <form className="inline-form" onSubmit={(event) => { event.preventDefault(); issue.mutate(String(new FormData(event.currentTarget).get("dueDate") || "")); }}><label className="field-label">Due date<input name="dueDate" type="date" /></label><button className="button button-primary" disabled={issue.isPending}>{issue.isPending ? "Issuing..." : "Issue invoice"}</button></form>}
          {detail.data.status !== "DRAFT" && detail.data.status !== "CANCELLED" && detail.data.status !== "PAID" && detail.data.balance > 0 && <form className="inline-form" onSubmit={submitPayment}>
            <label className="field-label">Amount<input name="amount" type="number" min="0.01" max={detail.data.balance} step="0.01" required /></label>
            <label className="field-label">Method<select name="method"><option value="BANK_TRANSFER">Bank transfer</option><option value="CASH">Cash</option><option value="CARD">Card</option><option value="UPI">UPI</option><option value="OTHER">Other</option></select></label>
            <label className="field-label">Reference<input name="reference" maxLength={120} /></label>
            <button className="button button-primary" disabled={payment.isPending}>{payment.isPending ? "Recording..." : "Record payment"}</button>
          </form>}
          {detail.data.status !== "CANCELLED" && detail.data.status !== "PAID" && detail.data.amountPaid === 0 && <button className="button button-secondary" disabled={cancelInvoice.isPending} onClick={() => { if (window.confirm("Cancel this unpaid invoice?")) cancelInvoice.mutate(); }}>{cancelInvoice.isPending ? "Cancelling..." : "Cancel invoice"}</button>}
        </div>
        <h3>Payment history</h3>
        {detail.data.payments?.length ? <div className="table-scroll"><table><thead><tr><th>DATE</th><th>METHOD</th><th>REFERENCE</th><th>RECORDED BY</th><th className="numeric">AMOUNT</th><th>STATUS</th><th>ACTION</th></tr></thead><tbody>{detail.data.payments.map((entry) => <tr key={entry.id}><td>{new Date(entry.paidAt).toLocaleString()}</td><td>{entry.method}</td><td>{entry.reference || "—"}</td><td>{entry.recordedBy}</td><td className="numeric">{money(entry.amount)}</td><td>{entry.reversed ? "Reversed" : "Recorded"}</td><td>{!entry.reversed && hasRole("ADMIN", "MANAGER") && <button className="text-action" onClick={() => { const reason = window.prompt("Reason for reversing this payment?"); if (reason?.trim()) reversePayment.mutate({ paymentId: entry.id, reason: reason.trim() }); }}>Reverse</button>}</td></tr>)}</tbody></table></div> : <EmptyState title="No payments recorded" detail="Payments will be listed here as they are entered." />}
      </>}
    </section>}
  </>;
}

function SupplierBillsPage() {
  const [creating, setCreating] = useState(false);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [search, setSearch] = useState("");
  const [errorMessage, setErrorMessage] = useState("");
  const queryClient = useQueryClient();
  const bills = useQuery({
    queryKey: ["supplier-bills", search],
    queryFn: async () => (await api.get<Page<SupplierBill>>("/supplier-bills", { params: { page: 0, size: 25, search: search || undefined } })).data,
  });
  const detail = useQuery({
    queryKey: ["supplier-bill", selectedId],
    queryFn: async () => (await api.get<SupplierBill>(`/supplier-bills/${selectedId}`)).data,
    enabled: selectedId !== null,
  });
  const orders = useQuery({
    queryKey: ["received-purchase-orders"],
    queryFn: async () => (await api.get<Page<OrderSummary>>("/purchase-orders", { params: { page: 0, size: 100, status: "RECEIVED" } })).data,
    enabled: creating,
  });
  const create = useMutation({
    mutationFn: async (payload: Record<string, unknown>) => (await api.post<SupplierBill>("/supplier-bills", payload)).data,
    onSuccess: (bill) => { setCreating(false); setSelectedId(bill.id); setErrorMessage(""); void queryClient.invalidateQueries({ queryKey: ["supplier-bills"] }); },
    onError: (reason) => setErrorMessage(getErrorMessage(reason)),
  });
  const payment = useMutation({
    mutationFn: async (payload: { amount: number; method: string; reference: string }) => api.post(`/supplier-bills/${selectedId}/payments`, { ...payload, idempotencyKey: crypto.randomUUID() }),
    onSuccess: () => { setErrorMessage(""); void queryClient.invalidateQueries({ queryKey: ["supplier-bill", selectedId] }); void queryClient.invalidateQueries({ queryKey: ["supplier-bills"] }); },
    onError: (reason) => setErrorMessage(getErrorMessage(reason)),
  });
  function submitPayment(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    payment.mutate({ amount: Number(data.get("amount")), method: String(data.get("method")), reference: String(data.get("reference") || "") });
  }
  return <>
    <PageHeader eyebrow="PURCHASING" title="Supplier bills" description="Track supplier invoices and payments against fully received purchase orders."
      action={<button className="button button-primary" onClick={() => setCreating(!creating)}><Plus size={16} /> Record supplier bill</button>} />
    {errorMessage && <div role="alert" className="inline-error order-error"><AlertTriangle size={15} />{errorMessage}</div>}
    {creating && <form className="panel product-form" onSubmit={(event) => { event.preventDefault(); const data = new FormData(event.currentTarget); create.mutate({
      purchaseOrderId: Number(data.get("purchaseOrderId")), supplierInvoiceNumber: String(data.get("supplierInvoiceNumber")),
      issuedDate: String(data.get("issuedDate")), dueDate: String(data.get("dueDate") || "") || null, amount: Number(data.get("amount")),
    }); }}>
      <div className="form-grid">
        <label className="field-label">Received purchase order<select name="purchaseOrderId" required defaultValue=""><option value="" disabled>Select order</option>{orders.data?.content.map((order) => <option key={order.id} value={order.id}>{order.orderNumber} · {order.supplierName}</option>)}</select></label>
        <label className="field-label">Supplier invoice number<input name="supplierInvoiceNumber" maxLength={120} required /></label>
        <label className="field-label">Invoice date<input name="issuedDate" type="date" required /></label>
        <label className="field-label">Due date<input name="dueDate" type="date" /></label>
        <label className="field-label">Invoice amount<input name="amount" type="number" min="0.01" step="0.01" required /></label>
      </div>
      <div className="form-actions"><button type="button" className="button button-secondary" onClick={() => setCreating(false)}>Cancel</button><button className="button button-primary" disabled={create.isPending || orders.isPending}>{create.isPending ? "Saving..." : "Save supplier bill"}</button></div>
    </form>}
    <section className="panel data-panel"><div className="toolbar"><label className="search-field"><Search size={16} /><input aria-label="Search supplier bills" value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Search bills or suppliers" /></label></div>
      {bills.isPending ? <div className="table-loading">Loading supplier bills...</div> : bills.isError ? <ErrorState error={bills.error} retry={() => bills.refetch()} /> : bills.data.content.length ? <div className="table-scroll"><table><thead><tr><th>SUPPLIER INVOICE</th><th>SUPPLIER</th><th>PURCHASE ORDER</th><th>STATUS</th><th className="numeric">AMOUNT</th><th className="numeric">OUTSTANDING</th></tr></thead><tbody>{bills.data.content.map((bill) => <tr key={bill.id}><td><button className="text-action" onClick={() => setSelectedId(bill.id)}>{bill.supplierInvoiceNumber}</button></td><td>{bill.supplierName}</td><td>{bill.purchaseOrderNumber}</td><td><StatusBadge status={bill.status} /></td><td className="numeric">{money(bill.amount)}</td><td className="numeric">{money(bill.balance)}</td></tr>)}</tbody></table></div> : <EmptyState title="No supplier bills" detail="Record a supplier invoice after receiving its purchase order." />}</section>
    {selectedId !== null && <section className="panel data-panel"><div className="panel-heading"><div><h2>{detail.data?.supplierInvoiceNumber || "Supplier bill"}</h2><p>{detail.data?.supplierName}</p></div><button className="icon-button" aria-label="Close bill details" onClick={() => setSelectedId(null)}><X size={16} /></button></div>
      {detail.isPending ? <div className="table-loading">Loading bill...</div> : detail.isError ? <ErrorState error={detail.error} retry={() => detail.refetch()} /> : detail.data && <>
        <div className="metric-grid"><MetricCard title="Bill amount" value={money(detail.data.amount)} note="Supplier invoice total" icon={CreditCard} tone="blue" /><MetricCard title="Paid" value={money(detail.data.amountPaid)} note="Recorded payments" icon={CreditCard} tone="green" /><MetricCard title="Outstanding" value={money(detail.data.balance)} note="Remaining balance" icon={CreditCard} tone="amber" /></div>
        {detail.data.balance > 0 && <form className="inline-form" onSubmit={submitPayment}><label className="field-label">Payment amount<input name="amount" type="number" min="0.01" max={detail.data.balance} step="0.01" required /></label><label className="field-label">Method<select name="method"><option value="BANK_TRANSFER">Bank transfer</option><option value="CASH">Cash</option><option value="CARD">Card</option><option value="UPI">UPI</option><option value="OTHER">Other</option></select></label><label className="field-label">Reference<input name="reference" maxLength={120} /></label><button className="button button-primary" disabled={payment.isPending}>{payment.isPending ? "Recording..." : "Record payment"}</button></form>}
        <h3>Payment history</h3>{detail.data.payments.length ? <div className="table-scroll"><table><thead><tr><th>DATE</th><th>METHOD</th><th>REFERENCE</th><th className="numeric">AMOUNT</th><th>STATUS</th><th>ACTION</th></tr></thead><tbody>{detail.data.payments.map((entry) => <tr key={entry.id}><td>{new Date(entry.paidAt).toLocaleString()}</td><td>{entry.method}</td><td>{entry.reference || "—"}</td><td className="numeric">{money(entry.amount)}</td><td>{entry.reversed ? "Reversed" : "Recorded"}</td><td>{!entry.reversed && hasRole("ADMIN", "MANAGER") && <button className="text-action" onClick={() => { const reason = window.prompt("Reason for reversing this supplier payment?"); if (reason?.trim()) void api.post(`/supplier-bills/${selectedId}/payments/${entry.id}/reverse`, { reason: reason.trim() }).then(() => { void queryClient.invalidateQueries({ queryKey: ["supplier-bill", selectedId] }); void queryClient.invalidateQueries({ queryKey: ["supplier-bills"] }); }).catch((error: unknown) => setErrorMessage(getErrorMessage(error))); }}>Reverse</button>}</td></tr>)}</tbody></table></div> : <EmptyState title="No supplier payments" detail="Payments will appear here after they are recorded." />}
      </>}
    </section>}
  </>;
}

function FinancialReportsPage() {
  const query = useQuery({
    queryKey: ["financial-summary"],
    queryFn: async () => (await api.get<FinancialSummary>("/reports/financial")).data,
  });
  return <>
    <PageHeader eyebrow="FINANCE" title="Financial summary" description="Receivables, payables, returns, taxes, and cash flow from recorded invoices and payments." />
    {query.isPending ? <div className="panel table-loading">Loading financial summary...</div> : query.isError ? <ErrorState error={query.error} retry={() => query.refetch()} /> : <>
      <div className="metric-grid">
        <MetricCard title="Gross sales" value={money(query.data.grossSales)} note="Fulfilled sales before returns" icon={TrendingUp} tone="blue" />
        <MetricCard title="Returns" value={money(query.data.returns)} note="Recorded customer returns" icon={RotateCcw} tone="amber" />
        <MetricCard title="Net revenue" value={money(query.data.netRevenue)} note="Sales less returned value" icon={CreditCard} tone="green" />
        <MetricCard title="Sales tax collected" value={money(query.data.salesTaxCollected)} note="Proportional to received invoice payments" icon={FileText} tone="blue" />
        <MetricCard title="Customer payments" value={money(query.data.customerPaymentsReceived)} note="Non-reversed invoice payments" icon={CreditCard} tone="green" />
        <MetricCard title="Customer outstanding" value={money(query.data.customerOutstanding)} note="Issued invoice balances" icon={CreditCard} tone="amber" />
        {query.data.purchaseExpenditure !== undefined && <MetricCard title="Purchase expenditure" value={money(query.data.purchaseExpenditure)} note="Recorded supplier invoices" icon={ShoppingCart} tone="blue" />}
        {query.data.supplierPaymentsMade !== undefined && <MetricCard title="Supplier payments" value={money(query.data.supplierPaymentsMade)} note="Non-reversed payments" icon={CreditCard} tone="green" />}
        {query.data.supplierOutstanding !== undefined && <MetricCard title="Supplier outstanding" value={money(query.data.supplierOutstanding)} note="Unpaid supplier bills" icon={CreditCard} tone="amber" />}
        <MetricCard title="Net cash flow" value={money(query.data.netCashFlow)} note="Customer payments less supplier payments" icon={Activity} tone={query.data.netCashFlow < 0 ? "amber" : "green"} />
      </div>
      <section className="panel data-panel"><div className="panel-heading"><div><h2>Financial definitions</h2><p>Figures are derived from recorded payment ledgers; reversals are excluded.</p></div></div>
        <ul><li>Net revenue is fulfilled sales value less recorded returns.</li><li>Customer balances include issued invoices only.</li><li>Supplier expenditure includes bills recorded against received purchase orders.</li><li>Cash flow reflects invoice payments received less supplier payments made.</li></ul>
      </section>
    </>}
  </>;
}

function NotificationsPage() {
  const queryClient = useQueryClient();
  const query = useQuery({
    queryKey: ["notifications"],
    queryFn: async () => (await api.get<Page<Notification>>("/notifications", { params: { page: 0, size: 50 } })).data,
  });
  const resolve = useMutation({
    mutationFn: async (id: number) => api.patch(`/notifications/${id}/resolve`),
    onSuccess: () => { void queryClient.invalidateQueries({ queryKey: ["notifications"] }); },
  });
  return <>
    <PageHeader eyebrow="OPERATIONS" title="Notifications" description="Low-stock alerts stay open until stock is replenished or they are resolved." />
    <section className="panel data-panel">{query.isPending ? <div className="table-loading">Loading notifications...</div> : query.isError ? <ErrorState error={query.error} retry={() => query.refetch()} /> : query.data.content.length ? <div className="table-scroll"><table><thead><tr><th>ALERT</th><th>SCOPE</th><th>CREATED</th><th>STATUS</th><th>ACTION</th></tr></thead><tbody>{query.data.content.map((item) => <tr key={item.id}><td>{item.message}</td><td>{(item.audience ?? "OPERATIONS").replaceAll("_", " ")}</td><td>{new Date(item.createdAt).toLocaleString()}</td><td><StatusBadge status={item.resolved ? "RESOLVED" : "OPEN"} /></td><td>{!item.resolved && <button className="text-action" disabled={resolve.isPending} onClick={() => resolve.mutate(item.id)}>Resolve</button>}</td></tr>)}</tbody></table></div> : <EmptyState title="You’re all caught up" detail="Relevant operational alerts will appear here when action is needed." />}</section>
  </>;
}

function SimpleDataPage({ title, path, detail }: { title: string; path: string; detail: string }) {
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<Record<string, unknown> | null>(null);
  const [search, setSearch] = useState("");
  const [activeFilter, setActiveFilter] = useState("ALL");
  const [supplierPage, setSupplierPage] = useState(0);
  const [supplierSort, setSupplierSort] = useState("name,asc");
  const [customerPage, setCustomerPage] = useState(0);
  const [customerSort, setCustomerSort] = useState("name,asc");
  const [selectedSupplier, setSelectedSupplier] = useState<number | null>(null);
  const [selectedCustomer, setSelectedCustomer] = useState<number | null>(null);
  const [formError, setFormError] = useState("");
  const queryClient = useQueryClient();
  const canCreate = (path === "/categories" && hasRole("ADMIN", "MANAGER"))
    || (path === "/suppliers" && hasRole("ADMIN", "MANAGER"))
    || (path === "/customers" && hasRole("ADMIN", "MANAGER", "SALES_STAFF"))
    || (path === "/users" && hasRole("ADMIN"));
  const canDeactivate = canCreate && ["/categories", "/suppliers", "/customers"].includes(path);
  const query = useQuery({
    queryKey: [path, search, activeFilter, supplierPage, supplierSort],
    queryFn: async () => (await api.get<Page<Record<string, unknown>>>(path, { params: { page: path === "/suppliers" ? supplierPage : path === "/customers" ? customerPage : 0, size: 25, sort: path === "/suppliers" ? supplierSort : path === "/customers" ? customerSort : undefined, search: search || undefined, active: path === "/suppliers" || path === "/customers" ? activeFilter === "ALL" ? undefined : activeFilter === "ACTIVE" : undefined } })).data,
  });
  const create = useMutation({
    mutationFn: async (form: FormData) => {
      const value = Object.fromEntries(form.entries());
      if (editing) return api.put(`${path}/${String(editing.id)}`, { ...value, contactPerson: value.contactPerson || null, email: value.email || null, phone: value.phone || null, address: value.address || null, notes: value.notes || null });
      if (path === "/categories") return api.post(path, value);
      if (path === "/suppliers") return api.post(path, { ...value, contactPerson: value.contactPerson || null, email: value.email || null, phone: value.phone || null, address: value.address || null, notes: value.notes || null });
      if (path === "/customers") return api.post(path, { ...value, email: value.email || null, phone: value.phone || null, billingAddress: value.billingAddress || null });
      return api.post(path, value);
    },
    onSuccess: () => { setCreating(false); setEditing(null); setFormError(""); void queryClient.invalidateQueries({ queryKey: [path] }); },
    onError: (reason) => setFormError(getErrorMessage(reason)),
  });
  const deactivate = useMutation({
    mutationFn: async (id: number) => api.delete(`${path}/${id}`),
    onSuccess: () => { void queryClient.invalidateQueries({ queryKey: [path] }); },
    onError: (reason) => setFormError(getErrorMessage(reason)),
  });
  const rows = query.data?.content ?? [];
  const supplierDetail = useQuery({
    queryKey: ["supplier-detail", selectedSupplier],
    enabled: path === "/suppliers" && selectedSupplier !== null,
    queryFn: async () => {
      const products = (await api.get<Page<{ id: number; sku: string; name: string; quantityOnHand: number; active: boolean }>>(`/suppliers/${selectedSupplier}/products`, { params: { page: 0, size: 25 } })).data;
      if (!hasRole("ADMIN", "MANAGER")) return { products: products.content, performance: null, orders: null };
      const [performance, orders] = await Promise.all([
        api.get<{ orderCount: number; completedOrders: number; openOrders: number; receivedPurchaseValue: number }>(`/suppliers/${selectedSupplier}/performance`),
        api.get<Page<{ id: number; orderNumber: string; status: string; total: number; createdAt: string }>>(`/suppliers/${selectedSupplier}/purchase-orders`, { params: { page: 0, size: 10, sort: "createdAt,desc" } }),
      ]);
      return { products: products.content, performance: performance.data, orders: orders.data.content };
    },
  });
  const customerDetail = useQuery({
    queryKey: ["customer-detail", selectedCustomer],
    enabled: path === "/customers" && selectedCustomer !== null,
    queryFn: async () => {
      const [performance, orders] = await Promise.all([
        api.get<{ orderCount: number; openOrders: number; revenueOrders: number; salesTotal: number }>(`/customers/${selectedCustomer}/performance`),
        api.get<Page<{ id: number; orderNumber: string; status: string; total: number; createdAt: string }>>(`/customers/${selectedCustomer}/orders`, { params: { page: 0, size: 10, sort: "createdAt,desc" } }),
      ]);
      return { performance: performance.data, orders: orders.data };
    },
  });
  const columns = useMemo(() => rows.length ? Object.keys(rows[0]).filter((key) => !["id", "createdAt", "updatedAt"].includes(key)).slice(0, 5) : [], [rows]);
  return <>
    <PageHeader eyebrow="WORKSPACE" title={title} description={detail}
      action={canCreate && <button className="button button-primary" onClick={() => { setEditing(null); setCreating(!creating); setFormError(""); }}><Plus size={16} /> Add {title === "User management" ? "user" : title.slice(0, -1).toLowerCase()}</button>} />
    {(path === "/suppliers" || path === "/customers") && <div className="panel form-grid"><label className="field-label">Search {title.toLowerCase()}<input aria-label={`Search ${title.toLowerCase()}`} value={search} onChange={(e) => { setSupplierPage(0); setCustomerPage(0); setSearch(e.target.value); }} placeholder="Name, contact or email" /></label><label className="field-label">Status<select aria-label={`Filter ${title.toLowerCase()} status`} value={activeFilter} onChange={(e) => { setSupplierPage(0); setCustomerPage(0); setActiveFilter(e.target.value); }}><option value="ALL">All statuses</option><option value="ACTIVE">Active</option><option value="INACTIVE">Inactive</option></select></label><label className="field-label">Sort {title.toLowerCase()}<select aria-label={`Sort ${title.toLowerCase()}`} value={path === "/suppliers" ? supplierSort : customerSort} onChange={(e) => path === "/suppliers" ? setSupplierSort(e.target.value) : setCustomerSort(e.target.value)}><option value="name,asc">Name A–Z</option><option value="name,desc">Name Z–A</option><option value="createdAt,desc">Recently added</option><option value="createdAt,asc">Oldest first</option></select></label></div>}
    {creating && <form className="panel product-form" onSubmit={(event) => { event.preventDefault(); create.mutate(new FormData(event.currentTarget)); }}>
      <div className="panel-heading"><div><h2>{editing ? "Edit supplier" : `New ${title === "User management" ? "user" : title.slice(0, -1).toLowerCase()}`}</h2><p>Enter the record details below.</p></div><button type="button" className="icon-button" aria-label="Close form" onClick={() => { setCreating(false); setEditing(null); }}><X size={18} /></button></div>
      <div className="form-grid">
        <label className="field-label">Name<input name="name" required maxLength={160} defaultValue={String(editing?.name ?? "")} /></label>
        {path !== "/categories" && <label className="field-label">Email<input name="email" type="email" maxLength={190} defaultValue={String(editing?.email ?? "")} /></label>}
        {path === "/categories" && <label className="field-label">Description<input name="description" maxLength={500} /></label>}
        {path === "/suppliers" && <><label className="field-label">Contact person<input name="contactPerson" maxLength={140} defaultValue={String(editing?.contactPerson ?? "")} /></label><label className="field-label">Phone<input name="phone" maxLength={40} defaultValue={String(editing?.phone ?? "")} /></label><label className="field-label">Address<input name="address" maxLength={500} defaultValue={String(editing?.address ?? "")} /></label><label className="field-label">Notes<input name="notes" maxLength={1000} defaultValue={String(editing?.notes ?? "")} /></label></>}
        {path === "/customers" && <><label className="field-label">Phone<input name="phone" maxLength={40} defaultValue={String(editing?.phone ?? "")} /></label><label className="field-label">Billing address<input name="billingAddress" maxLength={500} defaultValue={String(editing?.billingAddress ?? "")} /></label></>}
        {path === "/users" && <><label className="field-label">Password<input name="password" type="password" minLength={12} maxLength={72} required autoComplete="new-password" /></label><label className="field-label">Role<select name="role" required defaultValue="SALES_STAFF"><option value="ADMIN">Admin</option><option value="MANAGER">Manager</option><option value="INVENTORY_STAFF">Inventory manager</option><option value="SALES_STAFF">Sales staff</option></select></label></>}
      </div>
      {formError && <div role="alert" className="inline-error">{formError}</div>}
      <div className="form-actions"><button type="button" className="button button-secondary" onClick={() => { setCreating(false); setEditing(null); }}>Cancel</button><button className="button button-primary" disabled={create.isPending}>{create.isPending ? "Saving..." : "Save record"}</button></div>
    </form>}
    {formError && !creating && <div role="alert" className="inline-error order-error">{formError}</div>}
    <section className="panel data-panel">{query.isPending ? <div className="table-loading">Loading {title.toLowerCase()}...</div> : query.isError ? <ErrorState error={query.error} retry={() => query.refetch()} /> : rows.length ? <div className="table-scroll"><table><thead><tr>{columns.map((column) => <th key={column}>{column.replace(/([A-Z])/g, " $1").toUpperCase()}</th>)}{canDeactivate && <th>ACTION</th>}</tr></thead><tbody>{rows.map((row, index) => <tr key={String(row.id ?? index)}>{columns.map((column) => <td key={column}>{typeof row[column] === "object" ? JSON.stringify(row[column]) : String(row[column] ?? "—")}</td>)}{canDeactivate && <td>{path === "/suppliers" && <button className="text-action" onClick={() => setSelectedSupplier(Number(row.id))}>Details</button>} {path === "/customers" && <button className="text-action" onClick={() => setSelectedCustomer(Number(row.id))}>Details</button>} {["/suppliers", "/customers"].includes(path) && row.active === true && <button className="text-action" onClick={() => { setEditing(row); setCreating(true); }}>Edit</button>} {row.active === true && <button className="text-action danger-action" onClick={() => { if (window.confirm(`Deactivate ${String(row.name ?? "this record")}?`)) deactivate.mutate(Number(row.id)); }}>Deactivate</button>}</td>}</tr>)}</tbody></table></div> : <EmptyState title={`No ${title.toLowerCase()} yet`} detail="Records will appear here when they are available." />}{["/suppliers", "/customers"].includes(path) && query.data && <div className="form-actions"><span className="muted-inline">Page {query.data.number + 1} of {Math.max(query.data.totalPages, 1)} · {query.data.totalElements} {title.toLowerCase()}</span><button className="button button-secondary" disabled={(path === "/suppliers" ? supplierPage : customerPage) === 0} onClick={() => path === "/suppliers" ? setSupplierPage((p) => Math.max(0, p - 1)) : setCustomerPage((p) => Math.max(0, p - 1))}>Previous</button><button className="button button-secondary" disabled={(path === "/suppliers" ? supplierPage : customerPage) + 1 >= query.data.totalPages} onClick={() => path === "/suppliers" ? setSupplierPage((p) => p + 1) : setCustomerPage((p) => p + 1)}>Next</button></div>}</section>
    {path === "/suppliers" && selectedSupplier !== null && <section className="panel data-panel"><div className="panel-heading"><div><h2>Supplier details</h2><p>Catalogue and supplier activity</p></div><button className="button button-secondary" onClick={() => setSelectedSupplier(null)}>Close</button></div>{supplierDetail.isPending ? <div className="table-loading">Loading supplier details...</div> : supplierDetail.isError ? <ErrorState error={supplierDetail.error} retry={() => supplierDetail.refetch()} /> : <><div className="metrics-grid"><MetricCard title="Catalogue products" value={String(supplierDetail.data.products.length)} note="Linked products on this page" icon={Package} tone="blue" />{supplierDetail.data.performance && <><MetricCard title="Purchase orders" value={String(supplierDetail.data.performance.orderCount)} note={`${supplierDetail.data.performance.openOrders} open · ${supplierDetail.data.performance.completedOrders} received`} icon={ShoppingCart} tone="amber" /><MetricCard title="Received value" value={money(supplierDetail.data.performance.receivedPurchaseValue)} note="Supplier purchase performance" icon={CreditCard} tone="violet" /></>}</div>{supplierDetail.data.orders && <div className="table-scroll"><table><thead><tr><th>ORDER</th><th>STATUS</th><th>TOTAL</th><th>CREATED</th></tr></thead><tbody>{supplierDetail.data.orders.map((order) => <tr key={order.id}><td>{order.orderNumber}</td><td>{order.status}</td><td>{money(order.total)}</td><td>{new Date(order.createdAt).toLocaleDateString()}</td></tr>)}</tbody></table></div>}<div className="table-scroll"><table><thead><tr><th>SKU</th><th>PRODUCT</th><th>ON HAND</th><th>STATUS</th></tr></thead><tbody>{supplierDetail.data.products.map((product) => <tr key={product.id}><td>{product.sku}</td><td>{product.name}</td><td>{product.quantityOnHand}</td><td>{product.active ? "Active" : "Inactive"}</td></tr>)}</tbody></table></div></>}</section>}
    {path === "/customers" && selectedCustomer !== null && <section className="panel data-panel"><div className="panel-heading"><div><h2>Customer details</h2><p>Sales history and order performance</p></div><button className="button button-secondary" onClick={() => setSelectedCustomer(null)}>Close</button></div>{customerDetail.isPending ? <div className="table-loading">Loading customer details...</div> : customerDetail.isError ? <ErrorState error={customerDetail.error} retry={() => customerDetail.refetch()} /> : <><div className="metrics-grid"><MetricCard title="Sales orders" value={String(customerDetail.data.performance.orderCount)} note={`${customerDetail.data.performance.openOrders} open`} icon={ShoppingBag} tone="blue" /><MetricCard title="Revenue orders" value={String(customerDetail.data.performance.revenueOrders)} note="Fulfilled or partially fulfilled" icon={CreditCard} tone="violet" /><MetricCard title="Sales value" value={money(customerDetail.data.performance.salesTotal)} note="Recorded order totals" icon={TrendingUp} tone="amber" /></div><h3>Recent orders</h3>{customerDetail.data.orders.content.length ? <div className="table-scroll"><table><thead><tr><th>ORDER</th><th>STATUS</th><th>TOTAL</th><th>CREATED</th></tr></thead><tbody>{customerDetail.data.orders.content.map((order) => <tr key={order.id}><td>{order.orderNumber}</td><td><StatusBadge status={order.status} /></td><td>{money(order.total)}</td><td>{new Date(order.createdAt).toLocaleDateString()}</td></tr>)}</tbody></table></div> : <EmptyState title="No customer orders" detail="Sales orders for this customer will appear here." />}</>}</section>}
  </>;
}

function AiAssistantPage() {
  const [question, setQuestion] = useState("Which inventory risks should I review today?");
  const [result, setResult] = useState<{ answer?: string; mode?: string; warning?: string } | null>(null);
  const [error, setError] = useState("");
  const mutation = useMutation({
    mutationFn: async () => {
      return (await api.post("/ai/assistant", { question })).data as { answer?: string; mode?: string; warning?: string };
    },
    onSuccess: (data) => { setError(""); setResult(data); },
    onError: (reason) => { setResult(null); setError(getErrorMessage(reason)); },
  });
  return <div className="page-stack">
    <PageHeader eyebrow="INTELLIGENCE" title="AI Inventory Assistant" description="Ask inventory questions and review advisory insights grounded in current database records." />
    <section className="panel" style={{ maxWidth: 900 }}>
      <div className="panel-heading"><div><h2>Ask StockPilot AI</h2><p>Current inventory and recent operational totals are loaded securely from StockPilot. Recommendations are advisory.</p></div><Sparkles size={22} /></div>
      <form className="form-grid" onSubmit={(event) => { event.preventDefault(); mutation.mutate(); }}>
        <label className="field-label full-field">Your question<textarea rows={3} value={question} onChange={(event) => setQuestion(event.target.value)} minLength={3} maxLength={1500} required /></label>
        <div className="form-actions"><button className="button button-primary" type="submit" disabled={mutation.isPending || question.trim().length < 3}>{mutation.isPending ? "Thinking..." : "Ask assistant"}<Sparkles size={16} /></button></div>
      </form>
      {error && <div role="alert" className="inline-error">{error}</div>}
      {result && <div className="state-card" style={{ marginTop: 20, textAlign: "left" }}><div className="eyebrow">RESPONSE · {(result.mode ?? "AI").toUpperCase()}</div><p style={{ whiteSpace: "pre-wrap" }}>{result.answer}</p>{result.warning && <p className="field-error">{result.warning}</p>}</div>}
    </section>
    <p className="muted-copy">Privacy and safety: users cannot supply or override business context. The assistant cannot execute SQL or modify inventory; when the AI service is unavailable, StockPilot returns a database-backed summary.</p>
  </div>;
}

function SettingsPage() {
  const query = useQuery({
    queryKey: ["settings"],
    queryFn: async () => (await api.get<Record<string, string | number | boolean>>("/settings")).data,
  });
  return <>
    <PageHeader eyebrow="ADMINISTRATION" title="Settings" description="Review runtime settings configured for this StockPilot workspace." />
    <section className="panel settings-panel">{query.isPending ? <div className="table-loading">Loading settings...</div> : query.isError ? <ErrorState error={query.error} retry={() => query.refetch()} /> : <dl className="settings-list">{Object.entries(query.data).map(([key, value]) => <div key={key}><dt>{key.replace(/([A-Z])/g, " $1")}</dt><dd>{String(value)}</dd></div>)}</dl>}</section>
  </>;
}

function NotFound() {
  return <div className="not-found"><h1>Page not found</h1><p>The page you’re looking for doesn’t exist.</p><Link className="button button-primary" to="/">Back to overview</Link></div>;
}

export default function App() {
  return <Routes>
    <Route path="/login" element={getUser() ? <Navigate to="/" replace /> : <LoginPage />} />
    <Route element={<Guard />}>
      <Route element={<AppLayout />}>
        <Route index element={<DashboardPage />} />
        <Route path="inventory" element={<ProtectedRoute permission="inventory"><ProductPage inventoryOnly /></ProtectedRoute>} />
        <Route path="products" element={<ProtectedRoute permission="catalog"><ProductPage /></ProtectedRoute>} />
        <Route path="purchase-orders" element={<ProtectedRoute permission="purchaseOrders"><OrdersPage purchases /></ProtectedRoute>} />
        <Route path="goods-receiving" element={<ProtectedRoute permission="receiving"><GoodsReceivingPage /></ProtectedRoute>} />
        <Route path="supplier-returns" element={<ProtectedRoute permission="receiving"><SupplierReturnsPage /></ProtectedRoute>} />
        <Route path="purchase-analytics" element={<ProtectedRoute permission="purchaseAnalytics"><PurchaseAnalyticsPage /></ProtectedRoute>} />
        <Route path="supplier-bills" element={<ProtectedRoute permission="purchaseAnalytics"><SupplierBillsPage /></ProtectedRoute>} />
        <Route path="sales-orders" element={<ProtectedRoute permission="salesOrders"><OrdersPage /></ProtectedRoute>} />
        <Route path="sales-analytics" element={<ProtectedRoute permission="salesAnalytics"><SalesAnalyticsPage /></ProtectedRoute>} />
        <Route path="fulfillment-queue" element={<ProtectedRoute permission="fulfillment"><SalesFulfillmentPage /></ProtectedRoute>} />
        <Route path="categories" element={<ProtectedRoute permission="catalog"><SimpleDataPage title="Categories" path="/categories" detail="Organize products into clear, manageable groups." /></ProtectedRoute>} />
        <Route path="suppliers" element={<ProtectedRoute permission="suppliers"><SimpleDataPage title="Suppliers" path="/suppliers" detail="Manage the partners who keep your business supplied." /></ProtectedRoute>} />
        <Route path="customers" element={<ProtectedRoute permission="customers"><SimpleDataPage title="Customers" path="/customers" detail="Keep customer information available to your sales team." /></ProtectedRoute>} />
        <Route path="invoices" element={<ProtectedRoute permission="invoices"><InvoicePage /></ProtectedRoute>} />
        <Route path="financial-reports" element={<ProtectedRoute permission="financialReports"><FinancialReportsPage /></ProtectedRoute>} />
        <Route path="reports" element={<ProtectedRoute permission="reports"><SimpleDataPage title="Reports & analytics" path="/reports/summary" detail="Explore database-backed sales, stock, and purchasing reports." /></ProtectedRoute>} />
        <Route path="notifications" element={<ProtectedRoute permission="notifications"><NotificationsPage /></ProtectedRoute>} />
        <Route path="ai-assistant" element={<ProtectedRoute permission="ai"><AiAssistantPage /></ProtectedRoute>} />
        <Route path="audit-logs" element={<ProtectedRoute permission="audit"><SimpleDataPage title="Audit logs" path="/audit-logs" detail="Review business operations recorded for accountability." /></ProtectedRoute>} />
        <Route path="settings" element={<ProtectedRoute permission="settings"><SettingsPage /></ProtectedRoute>} />
        <Route path="users" element={<ProtectedRoute permission="users"><SimpleDataPage title="User management" path="/users" detail="Review the users and roles in your workspace." /></ProtectedRoute>} />
      </Route>
    </Route>
    <Route path="*" element={<NotFound />} />
  </Routes>;
}

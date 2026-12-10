import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import { api } from "./lib/api";
import App from "./App";

describe("application routes", () => {
  beforeEach(() => localStorage.clear());
  afterEach(() => { cleanup(); vi.restoreAllMocks(); });

  function renderApp(path: string) {
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    return render(<QueryClientProvider client={client}><MemoryRouter initialEntries={[path]}><App /></MemoryRouter></QueryClientProvider>);
  }

  it("shows the sign-in form for an unauthenticated user", () => {
    renderApp("/login");
    expect(screen.getByRole("heading", { name: "Sign in to StockPilot" })).toBeInTheDocument();
    expect(screen.getByLabelText("Work email")).toBeInTheDocument();
    expect(screen.getByLabelText("Password")).toBeInTheDocument();
  });

  it("redirects protected pages to login when the session is missing", () => {
    renderApp("/inventory");
    expect(screen.getByRole("heading", { name: "Sign in to StockPilot" })).toBeInTheDocument();
  });

  it("redirects manager away from admin-only routes", () => {
    localStorage.setItem("stockpilot-user", JSON.stringify({
      id: 2,
      name: "Operations Manager",
      email: "manager@stockpilot.local",
      role: "MANAGER",
    }));
    renderApp("/users");
    expect(screen.queryByText("User management")).not.toBeInTheDocument();
  });

  it("shows product filters and supplier-aware editor to managers", async () => {
    localStorage.setItem("stockpilot-user", JSON.stringify({
      id: 2,
      name: "Operations Manager",
      email: "manager@stockpilot.local",
      role: "MANAGER",
    }));
    const emptyPage = { content: [], totalElements: 0, totalPages: 0, number: 0 };
    const get = vi.spyOn(api, "get").mockResolvedValue({ data: emptyPage } as never);
    renderApp("/products");
    expect(await screen.findByRole("heading", { name: "Products" })).toBeInTheDocument();
    expect(screen.getByRole("combobox", { name: "Filter product status" })).toBeInTheDocument();
    expect(screen.getByRole("combobox", { name: "Filter stock status" })).toBeInTheDocument();
    expect(screen.getByRole("combobox", { name: "Sort products" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Add product" }));
    expect(await screen.findByLabelText("Preferred supplier")).toBeInTheDocument();
    get.mockRestore();
  });

  it("shows procurement receiving and analytics pages to inventory staff", async () => {
    localStorage.setItem("stockpilot-user", JSON.stringify({ id: 3, name: "Stock Clerk", email: "stock@stockpilot.local", role: "INVENTORY_STAFF" }));
    vi.spyOn(api, "get").mockResolvedValue({ data: { content: [], totalElements: 0, totalPages: 0, number: 0 } } as never);
    renderApp("/goods-receiving");
    expect(await screen.findByRole("heading", { name: "Goods receiving" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Supplier returns/ })).toBeInTheDocument();
  });

  it("keeps purchase management unavailable to sales staff", () => {
    localStorage.setItem("stockpilot-user", JSON.stringify({ id: 4, name: "Sales User", email: "sales@stockpilot.local", role: "SALES_STAFF" }));
    renderApp("/purchase-orders");
    expect(screen.queryByRole("heading", { name: "Purchase orders" })).not.toBeInTheDocument();
  });

  it("limits supplier finance to managers while allowing sales staff their invoice reports", async () => {
    localStorage.setItem("stockpilot-user", JSON.stringify({ id: 2, name: "Operations Manager", email: "manager@stockpilot.local", role: "MANAGER" }));
    vi.spyOn(api, "get").mockResolvedValue({ data: { content: [], totalElements: 0, totalPages: 0, number: 0 } } as never);
    renderApp("/supplier-bills");
    expect(await screen.findByRole("heading", { name: "Supplier bills" })).toBeInTheDocument();

    cleanup();
    localStorage.setItem("stockpilot-user", JSON.stringify({ id: 4, name: "Sales User", email: "sales@stockpilot.local", role: "SALES_STAFF" }));
    renderApp("/financial-reports");
    expect(await screen.findByRole("heading", { name: "Financial summary" })).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: /Supplier bills/ })).not.toBeInTheDocument();
  });

  it("allows inventory staff into the fulfillment queue without exposing sales administration", async () => {
    localStorage.setItem("stockpilot-user", JSON.stringify({ id: 3, name: "Stock Clerk", email: "stock@stockpilot.local", role: "INVENTORY_STAFF" }));
    vi.spyOn(api, "get").mockResolvedValue({ data: { content: [], totalElements: 0, totalPages: 0, number: 0 } } as never);
    renderApp("/fulfillment-queue");
    expect(await screen.findByRole("heading", { name: "Fulfillment queue" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Fulfillment queue/ })).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: /^Sales orders/ })).not.toBeInTheDocument();
  });

  it("shows database-backed sales analytics to sales staff", async () => {
    localStorage.setItem("stockpilot-user", JSON.stringify({ id: 4, name: "Sales User", email: "sales@stockpilot.local", role: "SALES_STAFF" }));
    vi.spyOn(api, "get").mockResolvedValue({ data: {
      totalRevenue: 0, pendingOrders: 0, activeOrders: 0, fulfilledOrders: 0, cancelledOrders: 0,
      topProducts: [], topCustomers: [], salesByCategory: [], dailyTrend: [],
    } } as never);
    renderApp("/sales-analytics");
    expect(await screen.findByRole("heading", { name: "Sales analytics" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Sales analytics/ })).toBeInTheDocument();
  });

  it("offers multiple server-priced product lines on sales order drafts", async () => {
    localStorage.setItem("stockpilot-user", JSON.stringify({ id: 4, name: "Sales User", email: "sales@stockpilot.local", role: "SALES_STAFF" }));
    vi.spyOn(api, "get").mockResolvedValue({ data: { content: [], totalElements: 0, totalPages: 0, number: 0 } } as never);
    renderApp("/sales-orders");
    fireEvent.click(await screen.findByRole("button", { name: "Create order" }));
    expect(await screen.findByRole("button", { name: /Add product line/ })).toBeInTheDocument();
    expect(screen.getByLabelText("Tax amount")).toBeInTheDocument();
    expect(screen.getByLabelText("Discount amount")).toBeInTheDocument();
  });
});

import { Component, DestroyRef, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { OrderService } from '../../core/services/order';
import { ProductService } from '../../core/services/product';
import { CreateOrderRequest, Order } from '../../models/order';
import { Product } from '../../models/product';

@Component({
  selector: 'app-orders',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './orders.html',
  styleUrl: './orders.css'
})
export class OrdersComponent implements OnInit {
  orders: Order[] = [];
  products: Product[] = [];
  selectedOrder: Order | null = null;
  loading = false;
  productLoading = false;
  submittingOrder = false;
  createFormOpen = false;
  errorMessage = '';
  createErrorMessage = '';
  successMessage = '';
  selectedProductId: number | null = null;
  quantityInput: number | null = 1;
  draftItems: { productId: number; quantity: number }[] = [];
  private productsLoaded = false;

  constructor(
    private orderService: OrderService,
    private productService: ProductService,
    private destroyRef: DestroyRef
  ) {}

  ngOnInit(): void {
    this.loadOrders();
    this.loadProducts();
  }

  loadOrders(): void {
    this.loading = true;

    this.orderService.getOrders()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (data: Order[]) => {
          this.orders = data;
          this.loading = false;
        },
        error: (error: unknown) => {
          console.error(error);
          this.errorMessage = 'Unable to load orders';
          this.loading = false;
        }
      });
  }

  openCreateOrder(): void {
    this.createFormOpen = true;
    this.createErrorMessage = '';
    this.successMessage = '';

    if (!this.productsLoaded && !this.productLoading) {
      this.loadProducts();
    }
  }

  private loadProducts(): void {
    this.productLoading = true;
    this.productService.getProducts()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          this.products = response.content ?? [];
          this.productsLoaded = true;
          this.productLoading = false;
        },
        error: (error: unknown) => {
          console.error(error);
          this.createErrorMessage = 'Unable to load products';
          this.productLoading = false;
        }
      });
  }

  closeCreateOrder(): void {
    if (this.submittingOrder) {
      return;
    }

    this.createFormOpen = false;
    this.resetCreateOrder();
  }

  addDraftItem(): void {
    if (
      this.selectedProductId === null ||
      !Number.isInteger(this.quantityInput) ||
      this.quantityInput === null ||
      this.quantityInput < 1 ||
      this.isProductAdded(this.selectedProductId)
    ) {
      return;
    }

    this.draftItems = [
      ...this.draftItems,
      { productId: this.selectedProductId, quantity: this.quantityInput }
    ];
    this.selectedProductId = null;
    this.quantityInput = 1;
    this.createErrorMessage = '';
  }

  removeDraftItem(productId: number): void {
    this.draftItems = this.draftItems.filter(item => item.productId !== productId);
  }

  isProductAdded(productId: number): boolean {
    return this.draftItems.some(item => item.productId === productId);
  }

  productName(productId: number): string {
    return this.products.find(product => product.id === productId)?.name
      ?? `Product #${productId}`;
  }

  createOrder(): void {
    if (
      this.submittingOrder ||
      this.draftItems.length === 0 ||
      this.draftItems.some(item => !Number.isInteger(item.quantity) || item.quantity < 1)
    ) {
      return;
    }

    const request: CreateOrderRequest = {
      items: this.draftItems.map(({ productId, quantity }) => ({ productId, quantity }))
    };

    this.submittingOrder = true;
    this.createErrorMessage = '';
    this.successMessage = '';

    this.orderService.createOrder(request)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (order) => {
          this.successMessage = `Order #${order.id} created successfully.`;
          this.createFormOpen = false;
          this.resetCreateOrder();
          this.submittingOrder = false;
          this.loadOrders();
        },
        error: (error: unknown) => {
          console.error(error);
          this.createErrorMessage = 'Unable to create order';
          this.submittingOrder = false;
        }
      });
  }

  viewOrderDetails(id: number): void {
    this.errorMessage = '';

    this.orderService.getOrderById(id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (order: Order) => {
          this.selectedOrder = order;
        },
        error: (error: unknown) => {
          console.error(error);
          this.errorMessage = 'Unable to load order details';
        }
      });
  }

  closeOrderDetails(): void {
    this.selectedOrder = null;
  }

  cancelOrder(id: number): void {
    this.errorMessage = '';

    if (!confirm(`Are you sure you want to cancel Order #${id}?`)) {
      return;
    }

    this.orderService.cancelOrder(id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.selectedOrder = null;
          this.loadOrders();
        },
        error: (error: unknown) => {
          console.error(error);
          this.errorMessage = 'Unable to cancel order';
        }
      });
  }

  private resetCreateOrder(): void {
    this.selectedProductId = null;
    this.quantityInput = 1;
    this.draftItems = [];
    this.createErrorMessage = '';
  }
}

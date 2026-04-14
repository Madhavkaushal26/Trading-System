export interface TradeEvent {
  eventId?: string;
  eventTime?: string;
  eventType?: string;
  execId?: string;
  buyOrderId?: string;
  sellOrderId?: string;
  symbol: string;
  execPrice?: number;
  execQty?: number;
  matchedAt?: string;
  // Additional order fields for display
  clOrdId?: string;
  orderId?: string;
  side: string;
  quantity: number;
  price: number;
  timestamp: string;
  status?: string;
  cumQty?: number;
  leavesQty?: number;
  avgPx?: number;
}

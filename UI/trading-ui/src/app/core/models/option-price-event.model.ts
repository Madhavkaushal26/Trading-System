export interface OptionPriceEvent {
  eventId: string;
  eventTime: string;
  symbol: string;
  contractId: string;
  spotPrice: number;
  callPrice: number;
  putPrice: number;
}

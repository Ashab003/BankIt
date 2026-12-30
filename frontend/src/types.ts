// The shape of the data the backend sends. The names match the DTO classes in Java.

export type Role = 'CUSTOMER' | 'ADMIN';

export interface User {
  userId: number;
  fullName: string;
  username: string;
  email: string;
  phoneNumber: string | null;
  status: string;
  createdAt: string | null;
  roles: Role[];
}

export interface Account {
  accountNo: string;
  balance: number;
  currency: string;
  status: string;
}

export interface Dashboard {
  totalBalance: number;
  beneficiaryCount: number;
  transactionsThisMonth: number;
  moneySentThisMonth: number;
  moneyReceivedThisMonth: number;
}

export type TransactionType = 'TRANSFER' | 'DEPOSIT' | 'WITHDRAWAL';

// one row in the history
export interface TransactionRow {
  transactionId: number;
  senderUsername: string;
  receiverUsername: string;
  amount: number;
  localDateTime: string;
  direction: 'SENT' | 'RECEIVED';
  transactionType: TransactionType;
}

export interface TransactionPage {
  transactions: TransactionRow[];
  currentPage: number;
  totalPages: number;
  hasNext: boolean;
  totalRecords: number;
}

// one transaction with all its details
export interface Transaction {
  transactionId: number;
  senderAccountNumber: string;
  receiverAccountNumber: string;
  amount: number;
  transactionType: TransactionType;
  status: string;
  referenceNumber: string;
  description: string | null;
  transactionDate: string;
}

// what a transfer was for, only the sender's assistant uses it
export type TransactionCategory =
  | 'FOOD'
  | 'SHOPPING'
  | 'RENT'
  | 'BILLS'
  | 'TRAVEL'
  | 'HEALTH'
  | 'ENTERTAINMENT'
  | 'OTHER';

export interface Beneficiary {
  beneficiaryId: number;
  fullName: string;
  email: string;
  phoneNumber: string | null;
  accountNumber: string;
  nickName: string | null;
}

export interface BeneficiarySearchResult {
  userId: number;
  fullName: string;
  email: string;
  phoneNumber: string | null;
  accountNumber: string;
}

export type RequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED';

export interface IncomingRequest {
  requestId: number;
  fullName: string;
  note: string | null;
  localDateTime: string;
  amount: number;
  status: RequestStatus;
}

export interface OutgoingRequest {
  requestId: number;
  fullName: string;
  amount: number;
  status: RequestStatus;
  note: string | null;
  createdAt: string;
}

export interface RequestCounts {
  pendingCount: number;
  approveCount: number;
  rejectCount: number;
  cancelCount: number;
}

export interface Notification {
  notificationId: number;
  title: string;
  message: string;
  type: string;
  read: boolean;
  createdAt: string;
}

// sent live over the WebSocket
export interface LiveNotification {
  title: string;
  message: string;
  type: string;
  timestamp: string;
}

// ---------- assistant ----------

export interface Conversation {
  conversationId: string;
  createdAt: string;
  lastUsedAt: string;
}

export interface ChatMessage {
  role: 'user' | 'assistant';
  text: string;
}

// ---------- admin ----------

export interface AdminAccount {
  userId: number;
  fullName: string;
  accountNumber: string;
  balance: number;
  currency: string;
  status: string;
}

export type FraudStatus = 'OPEN' | 'UNDER_REVIEW' | 'RESOLVED' | 'FALSE_POSITIVE';

export interface FraudAlert {
  alertId: number;
  rule: string;
  severity: string;
  status: FraudStatus;
  description: string;
  createdAt: string;
  transactionId: number;
  amount: number;
  senderName: string;
  senderAccountNumber: string;
  receiverName: string;
  receiverAccountNumber: string;
}

export interface FraudAlertPage {
  alerts: FraudAlert[];
  currentPage: number;
  totalPages: number;
  hasNext: boolean;
  totalRecords: number;
}

export interface AuditLog {
  logId: number;
  userId: number;
  username: string;
  action: string;
  timeStamp: string;
  description: string;
}

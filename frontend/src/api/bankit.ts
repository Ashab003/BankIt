// One function for each backend endpoint, so the pages never write a URL themselves.

import { request, requestFile } from './client';
import type {
  Account,
  AdminAccount,
  AuditLog,
  Beneficiary,
  BeneficiarySearchResult,
  ChatMessage,
  Conversation,
  Dashboard,
  FraudAlert,
  FraudAlertPage,
  FraudStatus,
  IncomingRequest,
  Notification,
  OutgoingRequest,
  RequestCounts,
  Transaction,
  TransactionCategory,
  TransactionPage,
  User,
} from '../types';

// Amounts are sent as text ("10.50"), so no digit is lost on the way to BigDecimal in Java.

// ---------- login and password ----------

export const login = (usernameOrEmail: string, password: string) =>
  request<{ token: string; message: string }>('POST', '/auth/login', { body: { usernameOrEmail, password } });

export const logout = () => request<void>('POST', '/auth/logout');

export interface RegisterData {
  fullName: string;
  username: string;
  email: string;
  password: string;
}

export const registerUser = (data: RegisterData) => request<void>('POST', '/auth/register-user', { body: data });

export const sendOtp = (email: string) => request<{ message: string }>('POST', '/auth/send-otp', { body: { email } });

export const verifyOtp = (email: string, otp: string) =>
  request<{ status: 'VALID' | 'INVALID'; resetToken: string | null }>('POST', '/auth/verify-otp', {
    body: { email, otp },
  });

export const resetPassword = (email: string, newPassword: string, resetToken: string) =>
  request<{ message: string }>('PUT', '/auth/forgot-password/reset', { body: { email, newPassword, resetToken } });

export const changePassword = (currentPassword: string, newPassword: string, confirmPassword: string) =>
  request<{ message: string }>('PUT', '/auth/change-password', {
    body: { currentPassword, newPassword, confirmPassword },
  });

// ---------- profile and account ----------

export const getMyProfile = () => request<User>('GET', '/users/me');

export const updateMyProfile = (data: { fullName: string; email: string; phoneNumber: string }) =>
  request<User>('PUT', '/users/me', { body: data });

export const getMyAccounts = (userId: number) => request<Account[]>('GET', `/account/${userId}`);

export const getDashboard = () => request<Dashboard>('GET', '/dashboard');

// ---------- transfers and transactions ----------

// The same key always means the same transfer, so sending it twice pays only once
export const transferMoney = (
  data: { recipientIdentifier: string; amount: string; description: string; category: TransactionCategory | null },
  idempotencyKey: string,
) =>
  request<Transaction>('POST', '/payment/transfer', { body: data, headers: { 'Idempotency-Key': idempotencyKey } });

export const getTransactions = (page: number, size: number) =>
  request<TransactionPage>('GET', `/transactions/my-transactions?page=${page}&size=${size}`);

export const getTransaction = (id: number) => request<Transaction>('GET', `/transactions/${id}`);

export const getStatement = (startDate: string, endDate: string) =>
  requestFile(`/statement/pdf?startDate=${startDate}&endDate=${endDate}`);

// ---------- beneficiaries ----------

export const getBeneficiaries = () => request<Beneficiary[]>('GET', '/beneficiary');

export const findAccount = (accountNumber: string) =>
  request<BeneficiarySearchResult>('GET', `/beneficiary/search/${encodeURIComponent(accountNumber)}`);

export const addBeneficiary = (accountNumber: string, nickName: string) =>
  request<void>('POST', '/beneficiary/add', { body: { accountNumber, nickName } });

export const updateNickName = (beneficiaryId: number, nickName: string) =>
  request<Beneficiary>('PUT', `/beneficiary/${beneficiaryId}/nickname`, { body: { nickName } });

export const removeBeneficiary = (beneficiaryId: number) => request<void>('DELETE', `/beneficiary/${beneficiaryId}`);

// ---------- payment requests ----------

export const sendPaymentRequest = (data: { recipientIdentifier: string; amount: string; note: string }) =>
  request<{ requestedFromName: string }>('POST', '/payment/send-request', { body: data });

export const getIncomingRequests = () => request<IncomingRequest[]>('GET', '/payment/load-incoming-req');

export const getOutgoingRequests = () => request<OutgoingRequest[]>('GET', '/payment/outgoing-request-lists');

export const getRequestCounts = () => request<RequestCounts>('GET', '/payment/stats-count');

export const approveRequest = (requestId: number) => request<void>('POST', `/payment/approve-request/${requestId}`);

export const rejectRequest = (requestId: number) => request<void>('POST', `/payment/reject-request/${requestId}`);

export const cancelRequest = (requestId: number) => request<void>('POST', `/payment/cancel-request/${requestId}`);

// ---------- notifications ----------

export const getNotifications = () => request<Notification[]>('GET', '/notification/all-notifications');

export const getUnreadCount = () => request<{ count: number }>('GET', '/notification/notification-count');

export const markAsRead = (notificationId: number) => request<void>('PATCH', `/notification/${notificationId}/read`);

export const markAllAsRead = () => request<void>('PATCH', '/notification/read-all');

// ---------- assistant ----------

export const getConversations = () => request<Conversation[]>('GET', '/assistant/conversations');

export const startConversation = () => request<Conversation>('POST', '/assistant/conversations');

export const getConversationMessages = (id: string) =>
  request<ChatMessage[]>('GET', `/assistant/conversations/${id}/messages`);

export const askAssistant = (id: string, message: string) =>
  request<{ answer: string }>('POST', `/assistant/conversations/${id}/messages`, { body: { message } });

export const deleteConversation = (id: string) => request<void>('DELETE', `/assistant/conversations/${id}`);

// ---------- admin ----------

export const getAllAccounts = () => request<AdminAccount[]>('GET', '/admin/accounts');

export const moveCash = (
  type: 'deposit' | 'withdraw',
  data: { accountNumber: string; amount: string; description: string },
  idempotencyKey: string,
) =>
  request<Transaction>('POST', `/admin/accounts/${type}`, {
    body: data,
    headers: { 'Idempotency-Key': idempotencyKey },
  });

export const setAccountFrozen = (accountNumber: string, frozen: boolean) =>
  request<AdminAccount>('POST', `/admin/accounts/${accountNumber}/${frozen ? 'freeze' : 'unfreeze'}`);

export const getAllUsers = () => request<User[]>('GET', '/users/all');

export const deleteUser = (userId: number) => request<void>('DELETE', `/users/${userId}`);

export const registerAdmin = (data: RegisterData) => request<void>('POST', '/auth/register-admin', { body: data });

export const getFraudAlerts = (status: FraudStatus | '', page: number, size: number) =>
  request<FraudAlertPage>('GET', `/admin/fraud-alerts?page=${page}&size=${size}${status ? `&status=${status}` : ''}`);

export const updateFraudStatus = (alertId: number, status: FraudStatus) =>
  request<FraudAlert>('PUT', `/admin/fraud-alerts/${alertId}/status`, { body: { status } });

export const getRecentLogs = () => request<AuditLog[]>('GET', '/audit-logs/recent');

export const getAllLogs = () => request<AuditLog[]>('GET', '/audit-logs');

export const getLogsByAction = (action: string) => request<AuditLog[]>('GET', `/audit-logs/action/${action}`);

export const getLogsByUser = (userId: string) => request<AuditLog[]>('GET', `/audit-logs/user/${userId}`);

export const getLogsBetween = (startDate: string, endDate: string) =>
  request<AuditLog[]>('GET', `/audit-logs/between?start=${startDate}T00:00:00&end=${endDate}T23:59:59`);

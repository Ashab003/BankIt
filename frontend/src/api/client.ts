// Every call to the backend goes through request() in this file.

const TOKEN_KEY = 'bankit-token';

// sessionStorage keeps the login when the page is refreshed and forgets it when the tab is closed
export const getToken = () => sessionStorage.getItem(TOKEN_KEY);
export const saveToken = (token: string) => sessionStorage.setItem(TOKEN_KEY, token);
export const clearToken = () => sessionStorage.removeItem(TOKEN_KEY);

export class ApiError extends Error {
  status: number;
  code: string;
  fields: Record<string, string>; // messages for single form fields, e.g. { email: "Email is not valid" }

  constructor(status: number, code: string, message: string, fields: Record<string, string> = {}) {
    super(message);
    this.status = status;
    this.code = code;
    this.fields = fields;
  }
}

// AuthContext sets this, so the app can go back to the login page when the login is no longer valid
let onSessionEnded = () => {};
export function setSessionEndedHandler(handler: () => void) {
  onSessionEnded = handler;
}

interface Options {
  body?: unknown;
  headers?: Record<string, string>;
}

async function send(method: string, path: string, options: Options = {}): Promise<Response> {
  const token = getToken();
  const headers: Record<string, string> = { ...options.headers };

  if (token) headers['Authorization'] = `Bearer ${token}`;
  if (options.body !== undefined) headers['Content-Type'] = 'application/json';

  let response: Response;
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
    });
  } catch {
    throw new ApiError(0, 'NO_CONNECTION', 'Cannot reach the server. Please check your connection and try again.');
  }

  if (response.ok) return response;

  const error = await readError(response);

  // The backend answers 403 without a body when the token is missing, expired or logged out.
  // The token is compared, because the user may have logged in again in the meantime.
  if (error.code === 'SESSION_ENDED' && token && token === getToken()) onSessionEnded();

  throw error;
}

async function readError(response: Response): Promise<ApiError> {
  const text = await response.text();

  let body: Record<string, string> | null = null;
  try {
    body = JSON.parse(text);
  } catch {
    // not JSON, handled below
  }

  if (body && typeof body.code === 'string') {
    return new ApiError(response.status, body.code, body.message);
  }

  // validation errors come as { fieldName: "message" }
  if (body && response.status === 400) {
    return new ApiError(400, 'VALIDATION', Object.values(body).join('. '), body);
  }

  if (response.status === 403) {
    return new ApiError(403, 'SESSION_ENDED', 'Your session has ended. Please log in again.');
  }

  return new ApiError(response.status, 'SERVER_ERROR', 'The server is not responding. Please try again in a moment.');
}

// for answers with JSON, or with no body at all
export async function request<T>(method: string, path: string, options?: Options): Promise<T> {
  const response = await send(method, path, options);
  const text = await response.text();

  if (!response.headers.get('Content-Type')?.includes('json')) return text as T;
  return JSON.parse(text) as T;
}

// for files
export async function requestFile(path: string): Promise<Blob> {
  const response = await send('GET', path);
  return response.blob();
}

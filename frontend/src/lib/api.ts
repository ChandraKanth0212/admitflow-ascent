
export interface ApiResponse<T> {
  success: boolean
  message: string
  data: T
}

export class ApiError extends Error {
  public readonly status: number

  constructor(message: string, status: number) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

async function readResponse<T>(response: Response): Promise<T> {
  if (response.status === 204) {
    return undefined as T
  }

  let result: ApiResponse<T> | null = null

  try {
    result = await response.json() as ApiResponse<T>
  } catch {
    // Handle empty or non-JSON responses.
  }

  if (!response.ok || !result?.success) {
    throw new ApiError(
      result?.message || `Request failed (${response.status})`,
      response.status,
    )
  }

  return result.data
}

export async function getCsrfToken(): Promise<string> {
  const response = await fetch('/api/v1/auth/csrf', {
    method: 'GET',
    credentials: 'include',
    headers: {
      Accept: 'application/json',
    },
  })

  return readResponse<string>(response)
}

export async function apiGet<T>(path: string): Promise<T> {
  const response = await fetch(path, {
    method: 'GET',
    credentials: 'include',
    headers: {
      Accept: 'application/json',
    },
  })

  return readResponse<T>(response)
}

export async function apiPost<T>(
  path: string,
  body: unknown,
): Promise<T> {
  const csrfToken = await getCsrfToken()

  const response = await fetch(path, {
    method: 'POST',
    credentials: 'include',
    headers: {
      Accept: 'application/json',
      'Content-Type': 'application/json',
      'X-CSRF-TOKEN': csrfToken,
    },
    body: JSON.stringify(body),
  })

  return readResponse<T>(response)
}

export async function loginStaff(credentials: {
  institutionCode: string
  email: string
  password: string
}): Promise<string> {
  return apiPost<string>('/api/v1/auth/login', credentials)
}

export async function logoutStaff(): Promise<void> {
  const csrfToken = await getCsrfToken()

  const response = await fetch('/api/v1/auth/logout', {
    method: 'POST',
    credentials: 'include',
    headers: {
      'X-CSRF-TOKEN': csrfToken,
    },
  })

  await readResponse<void>(response)
}

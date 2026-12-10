// The researcher's sign-in, kept for this browser tab only (sessionStorage).
// The JWT itself is checked by the backend on every request; expiresAt only saves
// a round trip when the token has obviously run out.
const KEY = 'adminAuth'

export function saveAuth({ token, expiresAt, username, role }) {
  sessionStorage.setItem(KEY, JSON.stringify({ token, expiresAt, username, role }))
}

export function getAuth() {
  try {
    const auth = JSON.parse(sessionStorage.getItem(KEY))
    if (!auth?.token) return null
    if (auth.expiresAt && Date.parse(auth.expiresAt) <= Date.now()) {
      clearAuth()
      return null
    }
    return auth
  } catch {
    return null
  }
}

export function clearAuth() {
  sessionStorage.removeItem(KEY)
}

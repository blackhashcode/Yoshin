import { useSyncExternalStore } from 'react'
import type { Me } from './types'

/**
 * The signed-in user's tokens. Kept in sessionStorage so a reload keeps the session and closing the
 * tab ends it. Prototype choice: move the refresh token to an httpOnly cookie before a pilot.
 */
export interface Session {
  accessToken: string
  refreshToken: string
  user: Me
}

const KEY = 'yoshin.session'
const listeners = new Set<() => void>()

function read(): Session | null {
  const raw = sessionStorage.getItem(KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as Session
  } catch {
    return null
  }
}

let current: Session | null = read()

export const session = {
  get: (): Session | null => current,
  set: (next: Session | null) => {
    current = next
    if (next) sessionStorage.setItem(KEY, JSON.stringify(next))
    else sessionStorage.removeItem(KEY)
    listeners.forEach((l) => {
      l()
    })
  },
  subscribe: (listener: () => void) => {
    listeners.add(listener)
    return () => {
      listeners.delete(listener)
    }
  },
}

export function useSession(): Session | null {
  return useSyncExternalStore(session.subscribe, session.get)
}

import type { QueryClient } from '@tanstack/react-query'

export function refreshData(cache: QueryClient) {
  return cache.invalidateQueries({ predicate: (query) => query.queryKey[0] !== 'auth' })
}

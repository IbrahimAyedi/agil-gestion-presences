export const mockApiPrefix = '/_agil_demo/api'
export const mockReadyPath = mockApiPrefix + '/_ready'
export const mockReadyHeader = 'x-agil-mock-ready'

const flag = import.meta.env.VITE_MOCK_MODE as string | undefined
export const demoMode = flag === undefined ? import.meta.env.MODE === 'demo' : flag === 'true'
const configuredUrl = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.trim()

export const apiBaseUrl = demoMode ? mockApiPrefix : configuredUrl?.replace(/\/+$/, '')

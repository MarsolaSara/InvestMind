export function jsonResponse(
  body: unknown,
  status = 200,
  requestId = 'server-request-id',
) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      'Content-Type': 'application/json',
      'X-Request-ID': requestId,
    },
  })
}

export function noContentResponse(requestId = 'server-request-id') {
  return new Response(null, {
    status: 204,
    headers: { 'X-Request-ID': requestId },
  })
}

function encodeJwtPart(value: object) {
  return btoa(JSON.stringify(value))
    .replace(/=/g, '')
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
}

export function createTestToken() {
  const header = encodeJwtPart({ alg: 'HS256', typ: 'JWT' })
  const payload = encodeJwtPart({
    sub: 'sara@example.com',
    id: 42,
    role: 'USER',
    tokenVersion: 0,
    iat: Math.floor(Date.now() / 1000),
    exp: Math.floor(Date.now() / 1000) + 3600,
  })

  return `${header}.${payload}.test-signature`
}

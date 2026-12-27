export function extractBearerToken(authHeader: string | undefined): string {
    if (!authHeader || !authHeader.startsWith('Bearer ')) {
        return ''
    }
    return authHeader.slice(7).trim()
}

export function timingSafeEqual(a: string, b: string): boolean {
    const enc = new TextEncoder()
    const bufA = enc.encode(a)
    const bufB = enc.encode(b)
    if (bufA.length !== bufB.length) {
        return false
    }
    let diff = 0
    for (let i = 0; i < bufA.length; i++) {
        diff |= bufA[i] ^ bufB[i]
    }
    return diff === 0
}

export function escapeHtml(value: string): string {
    return value
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;')
        .replaceAll("'", '&#39;')
}

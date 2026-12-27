export interface ResendSendParams {
    apiKey: string
    from: string
    to: string
    subject: string
    text: string
    html: string
}

export interface ResendSendResult {
    ok: boolean
    id: string | null
    status: number
}

export async function sendViaResend(params: ResendSendParams): Promise<ResendSendResult> {
    const response = await fetch('https://api.resend.com/emails', {
        method: 'POST',
        headers: {
            Authorization: `Bearer ${params.apiKey}`,
            'Content-Type': 'application/json'
        },
        body: JSON.stringify({
            from: params.from,
            to: [params.to],
            subject: params.subject,
            text: params.text,
            html: params.html
        })
    })

    if (!response.ok) {
        const detail = await response.text().catch(() => '')
        console.error('Resend API error:', response.status, detail.slice(0, 300))
        return {ok: false, id: null, status: response.status}
    }

    const body = (await response.json().catch(() => ({}))) as { id?: string }
    return {ok: true, id: body.id ?? null, status: response.status}
}

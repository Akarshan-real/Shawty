import type {EnqueuePayload} from '../types/email.ts'
import {escapeHtml} from '../utils/security.ts'

export interface EmailContent {
    subject: string
    text: string
    html: string
}

export function buildEmailContent(payload: EnqueuePayload): EmailContent {
    const name = payload.username?.trim() || 'there'

    switch (payload.reason) {
        case 'WELCOME': {
            const subject = 'Welcome to Shawty!'
            const text =
                `Hi ${name},\n\n` +
                'Welcome to Shawty! Your account is ready.\n' +
                'Create your first short link anytime at https://shawty.leshgo.win.\n\n' +
                'Links stay active for 7 days and auto-renew when popular and healthy.\n'
            const html =
                `<p>Hi ${escapeHtml(name)},</p>` +
                '<p>Welcome to <strong>Shawty</strong>! Your account is ready.</p>' +
                '<p>Create your first short link anytime at <a href="https://shawty.leshgo.win">shawty.leshgo.win</a>.</p>' +
                '<p>Links stay active for 7 days and auto-renew when popular and healthy.</p>'
            return {subject, text, html}
        }

        case 'ENCOURAGE_FIRST_LINK': {
            const subject = 'Ready to shorten your first link on Shawty?'
            const text =
                `Hi ${name},\n\n` +
                'You signed up for Shawty yesterday, and you have not created a short link yet.\n' +
                'Paste any URL at https://shawty.leshgo.win to get a clean 4-character link in seconds.\n'
            const html =
                `<p>Hi ${escapeHtml(name)},</p>` +
                '<p>You signed up for Shawty yesterday, and you haven&apos;t created a short link yet.</p>' +
                '<p>Paste any URL at <a href="https://shawty.leshgo.win">shawty.leshgo.win</a> to get a clean 4-character link in seconds.</p>'
            return {subject, text, html}
        }

        case 'LINKS_EXPIRING_SOON': {
            const links = payload.links ?? []
            const subject =
                links.length === 1
                    ? `Your Shawty link /${links[0].shortCode} expires soon`
                    : `${links.length} of your Shawty links expire within 12 hours`

            const textList = links
                .map((l) => `- ${l.shortUrl} -> ${l.longUrl} (expires ${l.expiresAt})`)
                .join('\n')
            const text =
                `Hi ${name},\n\n` +
                'The following Shawty link(s) have low recent traffic and will expire within 12 hours:\n\n' +
                `${textList}\n\n` +
                'Want to keep them active for another 7 days? Submit the same URL again while signed in before it expires.\n'

            const htmlItems = links
                .map(
                    (l) =>
                        `<li><a href="${escapeHtml(l.shortUrl)}">${escapeHtml(l.shortUrl)}</a> ` +
                        `&rarr; ${escapeHtml(l.longUrl)} <em>(expires ${escapeHtml(l.expiresAt)})</em></li>`
                )
                .join('')
            const html =
                `<p>Hi ${escapeHtml(name)},</p>` +
                '<p>The following Shawty link(s) have low recent traffic and will expire within <strong>12 hours</strong>:</p>' +
                `<ul>${htmlItems}</ul>` +
                '<p>Want to keep them active for another 7 days? Submit the same URL again while signed in before it expires.</p>'

            return {subject, text, html}
        }

        case 'PASSWORD_RESET_OTP': {
            const minutes = payload.expiresInMinutes ?? 10
            const otp = payload.otp ?? ''
            const subject = 'Your Shawty password reset code'
            const text =
                `Hi ${name},\n\n` +
                `Your password reset code is: ${otp}\n` +
                `This code expires in ${minutes} minutes. If you did not request this, you can ignore this email.\n`
            const html =
                `<p>Hi ${escapeHtml(name)},</p>` +
                `<p>Your password reset code is: <strong style="font-size:18px;letter-spacing:2px;">${escapeHtml(otp)}</strong></p>` +
                `<p>This code expires in ${minutes} minutes. If you did not request this, you can ignore this email.</p>`
            return {subject, text, html}
        }

        case 'DELETE_ACCOUNT_OTP': {
            const minutes = payload.expiresInMinutes ?? 10
            const otp = payload.otp ?? ''
            const subject = 'Confirm Shawty account deletion'
            const text =
                `Hi ${name},\n\n` +
                `Your account deletion verification code is: ${otp}\n` +
                `This code expires in ${minutes} minutes.\n\n` +
                'Deleting your account permanently removes your profile while keeping your existing short links active anonymously.\n' +
                'If you did not request this, ignore this email and consider changing your password.\n'
            const html =
                `<p>Hi ${escapeHtml(name)},</p>` +
                `<p>Your account deletion verification code is: <strong style="font-size:18px;letter-spacing:2px;">${escapeHtml(otp)}</strong></p>` +
                `<p>This code expires in ${minutes} minutes.</p>` +
                '<p>Deleting your account permanently removes your profile while keeping your existing short links active anonymously.</p>' +
                '<p>If you did not request this, ignore this email and consider changing your password.</p>'
            return {subject, text, html}
        }
    }
}

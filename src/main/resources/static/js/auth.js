/**
 * Shared authentication and CSRF utilities for BrewBuddy AI static pages.
 */

export function getCsrfTokenFromCookie() {
    const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/);
    return match ? decodeURIComponent(match[1]) : null;
}

export async function ensureCsrfToken() {
    let token = getCsrfTokenFromCookie();
    if (token) {
        return token;
    }
    try {
        const response = await fetch('/api/auth/csrf', { credentials: 'same-origin' });
        if (response.ok) {
            const data = await response.json();
            return data.token || getCsrfTokenFromCookie();
        }
    } catch (err) {
        console.warn('Could not retrieve CSRF token:', err);
    }
    return null;
}

export async function getCsrfHeaders() {
    const token = await ensureCsrfToken();
    return token ? { 'X-XSRF-TOKEN': token } : {};
}

export async function attachCsrfToForm(form) {
    if (!form) {
        return;
    }
    let csrfInput = form.querySelector('input[name="_csrf"]');
    if (!csrfInput) {
        csrfInput = document.createElement('input');
        csrfInput.type = 'hidden';
        csrfInput.name = '_csrf';
        form.appendChild(csrfInput);
    }

    const token = await ensureCsrfToken();
    if (token) {
        csrfInput.value = token;
    }

    form.addEventListener('submit', async (event) => {
        const currentToken = getCsrfTokenFromCookie();
        if (currentToken) {
            csrfInput.value = currentToken;
            return;
        }
        event.preventDefault();
        const fetchedToken = await ensureCsrfToken();
        if (fetchedToken) {
            csrfInput.value = fetchedToken;
        }
        form.submit();
    });
}

export async function extractProblemDetailMessage(response, fallback) {
    try {
        const contentType = response.headers.get('content-type') || '';
        if (contentType.includes('application/problem+json') || contentType.includes('application/json')) {
            const data = await response.json();
            return data.detail || data.title || fallback;
        }
        const text = await response.text();
        return text && text.trim() ? text : fallback;
    } catch {
        return fallback;
    }
}

export async function loadCurrentUser(targetElementId) {
    const el = document.getElementById(targetElementId);
    if (!el) {
        return;
    }
    try {
        const response = await fetch('/api/auth/me', { credentials: 'same-origin' });
        if (response.ok) {
            const data = await response.json();
            if (data && data.username) {
                el.textContent = data.username;
            }
        }
    } catch (err) {
        console.warn('Unable to load current user info:', err);
    }
}

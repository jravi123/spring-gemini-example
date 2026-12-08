/**
 * Frontend controller for the BrewBuddy AI My Profile page.
 */
import { attachCsrfToForm, extractProblemDetailMessage, getCsrfHeaders } from '/js/auth.js';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const currentUsernameEl = document.getElementById('currentUsername');
const profileUsernameEl = document.getElementById('profileUsername');
const profileCreatedAtEl = document.getElementById('profileCreatedAt');
const incompleteProfileNotice = document.getElementById('incompleteProfileNotice');
const profileAlert = document.getElementById('profileAlert');

const profileForm = document.getElementById('profileForm');
const firstNameInput = document.getElementById('firstName');
const lastNameInput = document.getElementById('lastName');
const emailInput = document.getElementById('email');
const saveProfileBtn = document.getElementById('saveProfileBtn');

const openDeleteDialogBtn = document.getElementById('openDeleteDialogBtn');
const deleteConfirmDialog = document.getElementById('deleteConfirmDialog');
const deleteAccountForm = document.getElementById('deleteAccountForm');
const deletePasswordInput = document.getElementById('deletePassword');
const deleteAlert = document.getElementById('deleteAlert');
const cancelDeleteBtn = document.getElementById('cancelDeleteBtn');
const confirmDeleteBtn = document.getElementById('confirmDeleteBtn');

attachCsrfToForm(document.getElementById('logoutForm'));

function showAlert(element, message, type) {
    element.textContent = message;
    element.className = `alert ${type === 'error' ? 'alert-error' : 'alert-success'}`;
}

function hideAlert(element) {
    element.textContent = '';
    element.className = 'alert alert-hidden';
}

function formatDate(isoTimestamp) {
    if (!isoTimestamp) {
        return '—';
    }
    const parsed = new Date(isoTimestamp);
    if (Number.isNaN(parsed.getTime())) {
        return '—';
    }
    return parsed.toLocaleDateString(undefined, {
        year: 'numeric',
        month: 'long',
        day: 'numeric'
    });
}

function applyProfileToView(profile) {
    const username = profile.username || '—';
    currentUsernameEl.textContent = username;
    profileUsernameEl.textContent = username;
    profileCreatedAtEl.textContent = formatDate(profile.createdAt);

    firstNameInput.value = profile.firstName || '';
    lastNameInput.value = profile.lastName || '';
    emailInput.value = profile.email || '';

    if (profile.profileComplete === false) {
        incompleteProfileNotice.className = 'alert alert-warning';
    } else {
        incompleteProfileNotice.className = 'alert alert-hidden';
    }
}

async function loadProfile() {
    hideAlert(profileAlert);
    try {
        const response = await fetch('/api/profile', {
            method: 'GET',
            credentials: 'same-origin'
        });

        if (response.status === 401) {
            window.location.href = '/login.html';
            return;
        }

        if (!response.ok) {
            const msg = await extractProblemDetailMessage(response, 'Unable to load your profile.');
            showAlert(profileAlert, msg, 'error');
            return;
        }

        const profile = await response.json();
        applyProfileToView(profile);
    } catch (err) {
        console.error('Error loading profile:', err);
        showAlert(profileAlert, 'Network error while loading your profile.', 'error');
    }
}

profileForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    hideAlert(profileAlert);

    const firstName = firstNameInput.value.trim();
    const lastName = lastNameInput.value.trim();
    const email = emailInput.value.trim();

    if (!firstName || firstName.length > 100) {
        showAlert(profileAlert, 'First name is required and must not exceed 100 characters.', 'error');
        return;
    }
    if (!lastName || lastName.length > 100) {
        showAlert(profileAlert, 'Last name is required and must not exceed 100 characters.', 'error');
        return;
    }
    if (!email || email.length > 254 || !EMAIL_PATTERN.test(email)) {
        showAlert(profileAlert, 'Please enter a valid email address.', 'error');
        return;
    }

    saveProfileBtn.disabled = true;
    saveProfileBtn.textContent = 'Saving...';

    try {
        const csrfHeaders = await getCsrfHeaders();
        const response = await fetch('/api/profile', {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
                ...csrfHeaders
            },
            credentials: 'same-origin',
            body: JSON.stringify({ firstName, lastName, email })
        });

        if (response.status === 401) {
            window.location.href = '/login.html';
            return;
        }

        if (!response.ok) {
            const msg = await extractProblemDetailMessage(response, 'Failed to update profile.');
            showAlert(profileAlert, msg, 'error');
            return;
        }

        const updated = await response.json();
        applyProfileToView(updated);
        showAlert(profileAlert, 'Your profile has been updated.', 'success');
    } catch (err) {
        console.error('Error updating profile:', err);
        showAlert(profileAlert, 'Network error while updating your profile.', 'error');
    } finally {
        saveProfileBtn.disabled = false;
        saveProfileBtn.textContent = 'Save Profile';
    }
});

function openDeleteDialog() {
    hideAlert(deleteAlert);
    deletePasswordInput.value = '';
    if (typeof deleteConfirmDialog.showModal === 'function') {
        deleteConfirmDialog.showModal();
    } else {
        deleteConfirmDialog.setAttribute('open', 'open');
    }
    deletePasswordInput.focus();
}

function closeDeleteDialog() {
    hideAlert(deleteAlert);
    deletePasswordInput.value = '';
    if (typeof deleteConfirmDialog.close === 'function') {
        deleteConfirmDialog.close();
    } else {
        deleteConfirmDialog.removeAttribute('open');
    }
}

openDeleteDialogBtn.addEventListener('click', openDeleteDialog);
cancelDeleteBtn.addEventListener('click', closeDeleteDialog);

deleteConfirmDialog.addEventListener('click', (event) => {
    if (event.target === deleteConfirmDialog) {
        closeDeleteDialog();
    }
});

deleteAccountForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    hideAlert(deleteAlert);

    const password = deletePasswordInput.value;
    if (!password || !password.trim()) {
        showAlert(deleteAlert, 'Please enter your current password to confirm account deletion.', 'error');
        return;
    }

    confirmDeleteBtn.disabled = true;
    confirmDeleteBtn.textContent = 'Deleting...';

    try {
        const csrfHeaders = await getCsrfHeaders();
        const response = await fetch('/api/profile', {
            method: 'DELETE',
            headers: {
                'Content-Type': 'application/json',
                ...csrfHeaders
            },
            credentials: 'same-origin',
            body: JSON.stringify({ password })
        });

        if (response.status === 401) {
            window.location.href = '/login.html';
            return;
        }

        if (!response.ok) {
            const msg = await extractProblemDetailMessage(
                response,
                'Could not delete account. Please verify your password and try again.'
            );
            showAlert(deleteAlert, msg, 'error');
            return;
        }

        window.location.href = '/login.html?deleted=true';
    } catch (err) {
        console.error('Error deleting account:', err);
        showAlert(deleteAlert, 'Network error while deleting your account.', 'error');
    } finally {
        confirmDeleteBtn.disabled = false;
        confirmDeleteBtn.textContent = 'Permanently Delete';
    }
});

loadProfile();

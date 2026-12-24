import { useEffect, useState } from 'react';

// Shared fetch helper: credentials + CSRF header for mutations + JSON error message.
async function apiRequest(url, options = {}) {
  const method = (options.method || 'GET').toUpperCase();
  const headers = { ...(options.headers || {}) };
  if (options.body !== undefined && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json';
  }
  if (method !== 'GET') {
    const token = document.cookie.match(/XSRF-TOKEN=([^;]+)/)?.[1];
    if (token) headers['X-XSRF-TOKEN'] = token;
  }

  const res = await fetch(url, { ...options, method, headers, credentials: 'same-origin' });
  if (!res.ok) {
    let message = `Request failed with status ${res.status}`;
    let data = null;
    try {
      data = await res.json();
      if (data && data.message) message = data.message;
    } catch {
      // non-JSON error body
    }
    const error = new Error(message);
    error.status = res.status;
    error.data = data;
    throw error;
  }
  if (res.status === 204) return null;
  return res.json();
}

const emptyForm = { fullName: '', phoneNumber: '', dateOfBirth: '', address: '' };

function toForm(profile) {
  return {
    fullName: profile.fullName ?? '',
    phoneNumber: profile.phoneNumber ?? '',
    dateOfBirth: profile.dateOfBirth ?? '',
    address: profile.address ?? '',
  };
}

function validate(form) {
  const errors = {};
  if (!form.fullName.trim()) errors.fullName = 'Full name is required';
  if (!form.phoneNumber.trim()) errors.phoneNumber = 'Phone number is required';
  if (!form.dateOfBirth) errors.dateOfBirth = 'Date of birth is required';
  else if (Number.isNaN(new Date(form.dateOfBirth).getTime())) errors.dateOfBirth = 'Enter a valid date';
  else if (new Date(form.dateOfBirth) > new Date()) errors.dateOfBirth = 'Date of birth cannot be in the future';
  if (!form.address.trim()) errors.address = 'Address is required';
  return errors;
}

function Field({ label, error, children }) {
  return (
    <label style={{ display: 'block', marginBottom: '0.75rem', textAlign: 'left' }}>
      {label}
      <div style={{ marginTop: '0.25rem' }}>{children}</div>
      {error && <span style={{ color: 'crimson', fontSize: '0.85em' }}>{error}</span>}
    </label>
  );
}

export default function CustomerProfilePage({ me, onLogout }) {
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [success, setSuccess] = useState(null);
  const [form, setForm] = useState(emptyForm);
  const [fieldErrors, setFieldErrors] = useState({});
  const [editing, setEditing] = useState(false);
  const [saving, setSaving] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let cancelled = false;
    async function load() {
      setLoading(true);
      setLoadError(null);
      try {
        const data = await apiRequest('/api/customers/me');
        if (cancelled) return;
        setProfile(data);
        setForm(toForm(data));
        setEditing(false);
      } catch (e) {
        if (cancelled) return;
        if (e.status === 404) {
          setProfile(null);
          setForm(emptyForm);
        } else {
          setLoadError(e.message);
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    load();
    return () => {
      cancelled = true;
    };
  }, [reloadKey]);

  function handleChange(e) {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  }

  async function handleSubmit(e) {
    e.preventDefault();
    const validationErrors = validate(form);
    setFieldErrors(validationErrors);
    if (Object.keys(validationErrors).length > 0) return;

    setSaving(true);
    setActionError(null);
    setSuccess(null);
    try {
      const isCreate = profile === null;
      const saved = await apiRequest(isCreate ? '/api/customers/profile' : '/api/customers/me', {
        method: isCreate ? 'POST' : 'PUT',
        body: JSON.stringify(form),
      });
      setProfile(saved);
      setForm(toForm(saved));
      setEditing(false);
      setSuccess(isCreate ? 'Profile created successfully.' : 'Profile updated successfully.');
    } catch (e) {
      setActionError(e.message);
    } finally {
      setSaving(false);
    }
  }

  function startEdit() {
    setForm(toForm(profile));
    setFieldErrors({});
    setActionError(null);
    setSuccess(null);
    setEditing(true);
  }

  function cancelEdit() {
    setEditing(false);
    setForm(profile ? toForm(profile) : emptyForm);
    setFieldErrors({});
    setActionError(null);
  }

  if (loading) {
    return (
      <main>
        <h1>Customer Profile</h1>
        <p>Loading...</p>
        <button onClick={onLogout}>Logout</button>
      </main>
    );
  }

  if (loadError) {
    return (
      <main>
        <h1>Customer Profile</h1>
        <p style={{ color: 'crimson' }}>{loadError}</p>
        <button
          onClick={() => {
            setLoadError(null);
            setReloadKey((k) => k + 1);
          }}
        >
          Retry
        </button>
        <button onClick={onLogout}>Logout</button>
      </main>
    );
  }

  const showForm = profile === null || editing;

  return (
    <main>
      <h1>Customer Profile</h1>
      <p>Logged in as {me.email}</p>
      <button onClick={onLogout}>Logout</button>

      {success && <p style={{ color: 'green' }}>{success}</p>}

      {showForm ? (
        <form onSubmit={handleSubmit} noValidate style={{ maxWidth: '28rem', textAlign: 'left', margin: '1rem auto' }}>
          <Field label="Full name" error={fieldErrors.fullName}>
            <input name="fullName" value={form.fullName} onChange={handleChange} style={{ width: '100%', padding: '0.4rem' }} />
          </Field>
          <Field label="Phone number" error={fieldErrors.phoneNumber}>
            <input name="phoneNumber" value={form.phoneNumber} onChange={handleChange} style={{ width: '100%', padding: '0.4rem' }} />
          </Field>
          <Field label="Date of birth" error={fieldErrors.dateOfBirth}>
            <input type="date" name="dateOfBirth" value={form.dateOfBirth} onChange={handleChange} style={{ padding: '0.4rem' }} />
          </Field>
          <Field label="Address" error={fieldErrors.address}>
            <textarea name="address" value={form.address} onChange={handleChange} rows={3} style={{ width: '100%', padding: '0.4rem' }} />
          </Field>

          {actionError && <p style={{ color: 'crimson' }}>{actionError}</p>}

          <button type="submit" disabled={saving}>
            {saving ? 'Saving...' : profile === null ? 'Create Profile' : 'Save Changes'}
          </button>
          {profile !== null && editing && (
            <button type="button" onClick={cancelEdit} style={{ marginLeft: '0.5rem' }}>
              Cancel
            </button>
          )}
        </form>
      ) : (
        <div style={{ maxWidth: '28rem', textAlign: 'left', margin: '1rem auto' }}>
          <h2>Profile Details</h2>
          <p><strong>Full name:</strong> {profile.fullName}</p>
          <p><strong>Phone number:</strong> {profile.phoneNumber}</p>
          <p><strong>Date of birth:</strong> {profile.dateOfBirth}</p>
          <p><strong>Address:</strong> {profile.address}</p>
          <button onClick={startEdit}>Edit</button>
        </div>
      )}
    </main>
  );
}

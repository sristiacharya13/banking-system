import { useEffect, useState } from 'react';
import apiRequest from './api.js';
import { Panel, gradient } from './ui.jsx';

const emptyForm = { fullName: '', phoneNumber: '', dateOfBirth: '', address: '' };
const field = 'w-full rounded-xl border border-white/10 bg-neutral-900 px-4 py-3 text-sm outline-none focus:border-purple-500/50';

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
    <label className="block">
      <span className="mb-1.5 block text-sm text-neutral-400">{label}</span>
      {children}
      {error && <span className="mt-1 block text-sm text-red-400">{error}</span>}
    </label>
  );
}

export default function CustomerProfilePage() {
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
          setEditing(true);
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
    } catch (err) {
      setActionError(err.message);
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
      <Panel className="max-w-xl" title="Profile">
        <p className="text-sm text-neutral-400">Loading...</p>
      </Panel>
    );
  }

  if (loadError) {
    return (
      <Panel className="max-w-xl" title="Profile">
        <p className="mb-4 text-sm text-red-400">{loadError}</p>
        <button
          type="button"
          className={`${gradient} rounded-xl px-5 py-2.5 text-sm font-medium`}
          onClick={() => {
            setLoadError(null);
            setReloadKey((k) => k + 1);
          }}
        >
          Retry
        </button>
      </Panel>
    );
  }

  const showForm = profile === null || editing;
  const secondary = 'rounded-xl border border-white/10 bg-white/5 px-5 py-2.5 text-sm hover:bg-white/10';

  return (
    <Panel
      className="max-w-xl"
      title={profile === null ? 'Create your profile' : editing ? 'Edit profile' : 'Profile'}
      action={
        profile && !editing ? (
          <button type="button" className={secondary} onClick={startEdit}>
            Edit
          </button>
        ) : null
      }
    >
      {success && <p className="mb-4 text-sm text-emerald-300">{success}</p>}

      {showForm ? (
        <form onSubmit={handleSubmit} noValidate className="space-y-4">
          <Field label="Full name" error={fieldErrors.fullName}>
            <input
              className={field}
              name="fullName"
              autoComplete="name"
              placeholder="Your full name"
              value={form.fullName}
              onChange={handleChange}
            />
          </Field>
          <Field label="Phone number" error={fieldErrors.phoneNumber}>
            <input
              className={field}
              name="phoneNumber"
              type="tel"
              autoComplete="tel"
              placeholder="10-digit mobile number"
              value={form.phoneNumber}
              onChange={handleChange}
            />
          </Field>
          <Field label="Date of birth" error={fieldErrors.dateOfBirth}>
            <input
              className={field}
              type="date"
              name="dateOfBirth"
              value={form.dateOfBirth}
              onChange={handleChange}
            />
          </Field>
          <Field label="Address" error={fieldErrors.address}>
            <textarea
              className={`${field} min-h-[6rem] resize-y`}
              name="address"
              autoComplete="street-address"
              placeholder="Residential address"
              rows={3}
              value={form.address}
              onChange={handleChange}
            />
          </Field>

          {actionError && <p className="text-sm text-red-400">{actionError}</p>}

          <div className="flex flex-wrap gap-3 pt-1">
            <button
              type="submit"
              disabled={saving}
              className={`${gradient} rounded-xl px-5 py-2.5 text-sm font-medium disabled:opacity-50`}
            >
              {saving ? 'Saving...' : profile === null ? 'Create profile' : 'Save changes'}
            </button>
            {profile !== null && editing && (
              <button type="button" className={secondary} onClick={cancelEdit}>
                Cancel
              </button>
            )}
          </div>
        </form>
      ) : (
        <dl className="grid gap-4 sm:grid-cols-2">
          {[
            ['Full name', profile.fullName],
            ['Phone number', profile.phoneNumber],
            ['Date of birth', profile.dateOfBirth],
            ['Address', profile.address],
          ].map(([label, value]) => (
            <div key={label} className={label === 'Address' ? 'sm:col-span-2' : ''}>
              <dt className="text-xs uppercase tracking-wide text-neutral-500">{label}</dt>
              <dd className="mt-1 text-sm text-neutral-100">{value || '—'}</dd>
            </div>
          ))}
        </dl>
      )}
    </Panel>
  );
}

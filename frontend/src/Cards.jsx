import { useEffect, useState } from 'react';
import apiRequest from './api.js';

export default function Cards({ isCustomer }) {
  const [cards, setCards] = useState([]);
  const [accounts, setAccounts] = useState([]);
  const [accountId, setAccountId] = useState('');
  const [error, setError] = useState('');

  const load = async () =>
    setCards(await apiRequest(isCustomer ? '/api/cards/me' : '/api/cards'));

  useEffect(() => {
    load().catch((e) => setError(e.message));
    if (isCustomer) {
      apiRequest('/api/accounts/me').then(setAccounts).catch((e) => setError(e.message));
    }
  }, []);

  async function send(url, method, body) {
    setError('');
    try {
      await apiRequest(url, { method, body: body && JSON.stringify(body) });
      await load();
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <section>
      <h2>Debit Cards</h2>
      {isCustomer && (
        <>
          <select value={accountId} onChange={(e) => setAccountId(e.target.value)}>
            <option value="">Select account</option>
            {accounts.filter((a) => a.status === 'ACTIVE').map((a) => (
              <option key={a.id} value={a.id}>{a.accountNumber}</option>
            ))}
          </select>
          <button disabled={!accountId}
            onClick={() => send('/api/cards', 'POST', { accountId: Number(accountId) })}>
            Request card
          </button>
        </>
      )}
      {error && <p style={{ color: 'crimson' }}>{error}</p>}
      <ul>
        {cards.map((c) => (
          <li key={c.id}>
            {c.maskedNumber} on {c.accountNumber}: {c.status}
            {c.expiryDate && `, expires ${c.expiryDate}`}
            {c.remarks && `, ${c.remarks}`}
            {isCustomer && c.status === 'ISSUED' && (
              <button onClick={() => send(`/api/cards/${c.id}/activate`, 'PUT')}>Activate</button>
            )}
            {!isCustomer && c.status === 'REQUESTED' && (
              <>
                <button onClick={() => send(`/api/cards/${c.id}/approve`, 'PUT')}>Approve</button>
                <button onClick={() => {
                  const reason = window.prompt('Rejection reason:');
                  if (reason !== null) send(`/api/cards/${c.id}/reject`, 'PUT', { reason });
                }}>Reject</button>
              </>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}
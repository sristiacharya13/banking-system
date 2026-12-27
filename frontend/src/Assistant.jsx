import { useState } from 'react';
import apiRequest from './api.js';

export default function Assistant({ onDone }) {
  const [question, setQuestion] = useState('');
  const [answer, setAnswer] = useState('');
  const [actions, setActions] = useState([]);
  const [busy, setBusy] = useState(false);

  async function ask(e) {
    e.preventDefault();
    setBusy(true);
    setActions([]);
    setAnswer('Thinking...');
    try {
      const data = await apiRequest('/api/assistant', {
        method: 'POST',
        body: JSON.stringify({ question }),
      });
      setAnswer(data.answer);
      setActions(data.actions || []);
    } catch (err) {
      setAnswer(err.message);
    }
    setBusy(false);
  }

  async function confirm(action) {
    if (action.warning && !window.confirm(action.warning)) return;
    setBusy(true);
    setActions([]);
    try {
      await apiRequest(action.url, {
        method: action.method,
        body: action.body ? JSON.stringify(action.body) : undefined,
      });
      setAnswer(`Done: ${action.label}.`);
      onDone?.();
    } catch (err) {
      setAnswer(err.message);
    }
    setBusy(false);
  }

  return (
    <section>
      <h2>Ask your banking assistant</h2>
      <form onSubmit={ask}>
        <input required maxLength={300} value={question}
          placeholder="Freeze my card ending 1234"
          onChange={(e) => setQuestion(e.target.value)} />
        <button disabled={busy}>Ask</button>
      </form>
      <p style={{ whiteSpace: 'pre-line' }}>{answer}</p>
      {actions.map((a) => (
        <button key={a.label} disabled={busy} onClick={() => confirm(a)}>{a.label}</button>
      ))}
    </section>
  );
}
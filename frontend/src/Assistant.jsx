import { useState } from 'react';
import apiRequest from './api.js';

export default function Assistant() {
  const [question, setQuestion] = useState('');
  const [answer, setAnswer] = useState('');
  const [busy, setBusy] = useState(false);

  async function ask(e) {
    e.preventDefault();
    setBusy(true);
    setAnswer('Thinking...');
    try {
      const data = await apiRequest('/api/assistant', {
        method: 'POST',
        body: JSON.stringify({ question }),
      });
      setAnswer(data.answer);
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
          placeholder="Which beneficiaries are still pending, and why?"
          onChange={(e) => setQuestion(e.target.value)} />
        <button disabled={busy}>Ask</button>
      </form>
      <p style={{ whiteSpace: 'pre-line' }}>{answer}</p>
    </section>
  );
}
import { useState, type FormEvent } from 'react';
import { Download } from 'lucide-react';
import { getStatement } from '../api/bankit';
import Field from '../components/Field';
import PageHeader from '../components/PageHeader';
import { FormError } from '../components/States';
import { useToast } from '../context/ToastContext';
import { toDateInput } from '../utils/format';

export default function Statements() {
  const now = new Date();
  const today = toDateInput(now);
  const [startDate, setStartDate] = useState(toDateInput(new Date(now.getFullYear(), now.getMonth(), 1)));
  const [endDate, setEndDate] = useState(today);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const showToast = useToast();

  async function submit(event: FormEvent) {
    event.preventDefault();

    if (!startDate || !endDate) return setError('Choose both dates');
    if (endDate < startDate) return setError('The end date cannot be before the start date');
    if (endDate > today) return setError('The end date cannot be in the future');

    setBusy(true);
    setError('');
    try {
      const pdf = await getStatement(startDate, endDate);

      // a link which is clicked by the code, this is how a browser saves a file
      const link = document.createElement('a');
      link.href = URL.createObjectURL(pdf);
      link.download = `BankIt_Statement_${startDate}_to_${endDate}.pdf`;
      link.click();
      setTimeout(() => URL.revokeObjectURL(link.href), 10000);
      showToast('success', 'Your statement was downloaded.');
    } catch (problem) {
      setError((problem as Error).message);
    }
    setBusy(false);
  }

  return (
    <>
      <PageHeader title="Statements" text="Download your transactions as a PDF." />
      <section className="card narrow">
        <form onSubmit={submit} noValidate>
          <div className="form-row">
            <Field label="From" type="date" value={startDate} max={today}
              onChange={(event) => setStartDate(event.target.value)} />
            <Field label="To" type="date" value={endDate} max={today}
              onChange={(event) => setEndDate(event.target.value)} />
          </div>
          <FormError message={error} />
          <button className="button" disabled={busy}>
            <Download size={18} /> {busy ? 'Preparing…' : 'Download PDF'}
          </button>
        </form>
      </section>
    </>
  );
}

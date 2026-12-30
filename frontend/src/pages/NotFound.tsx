import { Link } from 'react-router-dom';
import PageHeader from '../components/PageHeader';

export default function NotFound() {
  return (
    <>
      <PageHeader title="Page not found" text="This page does not exist." />
      <Link className="button" to="/">Go to home</Link>
    </>
  );
}

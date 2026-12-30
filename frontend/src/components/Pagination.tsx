import { ChevronLeft, ChevronRight } from 'lucide-react';

interface Props {
  page: number; // the first page is 0, like in the backend
  totalPages: number;
  onChange: (page: number) => void;
}

export default function Pagination({ page, totalPages, onChange }: Props) {
  if (totalPages <= 1) return null;

  return (
    <div className="pagination">
      <button className="button secondary small" disabled={page === 0} onClick={() => onChange(page - 1)}>
        <ChevronLeft size={16} /> Previous
      </button>
      <span>
        Page {page + 1} of {totalPages}
      </span>
      <button className="button secondary small" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>
        Next <ChevronRight size={16} />
      </button>
    </div>
  );
}

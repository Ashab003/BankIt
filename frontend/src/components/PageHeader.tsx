import { useEffect, type ReactNode } from 'react';

interface Props {
  title: string;
  text?: string;
  children?: ReactNode; // buttons on the right
}

export default function PageHeader({ title, text, children }: Props) {
  useEffect(() => {
    document.title = `${title} | BankIt`;
  }, [title]);

  return (
    <div className="page-header">
      <div>
        <h1>{title}</h1>
        {text && <p>{text}</p>}
      </div>
      {children && <div className="buttons">{children}</div>}
    </div>
  );
}

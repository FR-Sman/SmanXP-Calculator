import { useMemo } from 'react';
import { exprToLatex, renderLatexToHtml } from '../lib/mathEngine';

interface MathTextProps {
  expr?: string;
  latex?: string;
  displayMode?: boolean;
  className?: string;
}

export function MathText({ expr, latex, displayMode = false, className = '' }: MathTextProps) {
  const html = useMemo(() => {
    const tex = latex !== undefined ? latex : expr ? exprToLatex(expr) : '';
    return renderLatexToHtml(tex, displayMode);
  }, [expr, latex, displayMode]);

  if (!html) return null;

  return (
    <span
      className={className}
      dangerouslySetInnerHTML={{ __html: html }}
    />
  );
}

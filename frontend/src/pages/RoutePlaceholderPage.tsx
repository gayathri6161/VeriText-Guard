interface RoutePlaceholderPageProps {
  title: string;
  routePath: string;
  description: string;
}

export function RoutePlaceholderPage({
  title,
  routePath,
  description
}: RoutePlaceholderPageProps) {
  return (
    <section className="vtg-card" aria-labelledby="route-placeholder-heading">
      <h1 id="route-placeholder-heading">{title}</h1>
      <p className="vtg-subtitle">
        Route active: <code>{routePath}</code>
      </p>
      <div className="vtg-notice" role="note">
        {description}
      </div>
    </section>
  );
}



export default function RubricPdf({ url }) {
  return (
    <div className="scan rubric-pdf-document">
      <div>
        <strong>HƯỚNG DẪN CHẤM</strong>
      </div>
      {url ? (
        <iframe title="PDF hướng dẫn chấm" src={url} className="scan-pdf" />
      ) : (
        <article>
          <h3>Chưa có PDF hướng dẫn chấm</h3>
        </article>
      )}
    </div>
  );
}



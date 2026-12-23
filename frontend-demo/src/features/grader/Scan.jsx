

export default function Scan({ pseudonym, url }) {
  return (
    <div className="scan">
      <div>
        <strong>PHÁCH: {pseudonym}</strong>
      </div>
      {url ? (
        <iframe title={`Bài làm ${pseudonym}`} src={url} className="scan-pdf" />
      ) : (
        <article>
          <h3>Không có bản bài làm</h3>
          <p>Không thể lấy URL bản ẩn danh từ máy chủ.</p>
        </article>
      )}
    </div>
  );
}



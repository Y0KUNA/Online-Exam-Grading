export default function ExamInfo({ exam }) {
  return (
    <div className="info">
      <div><span>Môn thi</span><b>{exam.subject}</b></div>
      <div><span>Thời gian thi</span><b>{exam.time}</b></div>
      <div><span>Khối / Lớp</span><b>{exam.classes}</b></div>
      <div>
        <span>Chấm chéo</span>
        <b>{exam.crossGradingEnabled ? `${exam.graderCount} giám khảo · ngưỡng ${Number(exam.differenceThreshold ?? 0).toFixed(2)}` : "Không chấm chéo"}</b>
      </div>
    </div>
  );
}

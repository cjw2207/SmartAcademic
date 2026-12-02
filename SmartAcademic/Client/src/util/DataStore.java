package util;

import java.io.*;
import java.nio.file.*;
import model.AppData;

/**
 * 파일 저장소.
 * 새 데이터는 임시 파일에 완전히 기록한 뒤 기존 파일과 교체한다.
 * 교체 전에 기존 파일을 백업하여 저장 중 오류에 대비한다.
 */
public class DataStore {
    private final Path path = Paths.get("data", "smart-academic.dat");
    private final Path backupPath = Paths.get("data", "smart-academic.dat.bak");
    private final Path tempPath = Paths.get("data", "smart-academic.dat.tmp");

    public void save(AppData data) throws IOException {
        Files.createDirectories(path.getParent());

        // 먼저 임시 파일에 전체 데이터를 기록한다.
        try (ObjectOutputStream out = new ObjectOutputStream(
                Files.newOutputStream(tempPath, StandardOpenOption.CREATE,
                        StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE))) {
            out.writeObject(data);
            out.flush();
        }

        // 기존 파일이 있으면 교체 전에 백업한다.
        if (Files.exists(path)) {
            Files.copy(path, backupPath, StandardCopyOption.REPLACE_EXISTING);
        }

        // 가능한 경우 원자적으로 교체한다.
        try {
            Files.move(tempPath, path, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(tempPath, path, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tempPath);
        }
    }

    public AppData load() throws IOException, ClassNotFoundException {
        if (!Files.exists(path)) {
            return new AppData();
        }

        try {
            return read(path);
        } catch (IOException | ClassNotFoundException primaryError) {
            // 기본 파일이 손상된 경우 백업 파일을 복구 시도한다.
            if (Files.exists(backupPath)) {
                try {
                    AppData recovered = read(backupPath);
                    Files.copy(backupPath, path, StandardCopyOption.REPLACE_EXISTING);
                    return recovered;
                } catch (IOException | ClassNotFoundException backupError) {
                    primaryError.addSuppressed(backupError);
                }
            }
            throw new IOException("기본 데이터 파일과 백업 파일을 모두 읽지 못했어. "
                    + "원본 파일은 삭제하지 않았어.", primaryError);
        }
    }

    private AppData read(Path file) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(file))) {
            Object value = in.readObject();
            if (!(value instanceof AppData)) {
                throw new IOException("데이터 파일 형식이 올바르지 않아.");
            }
            return (AppData) value;
        }
    }
}

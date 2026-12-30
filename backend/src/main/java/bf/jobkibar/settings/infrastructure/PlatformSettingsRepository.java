package bf.jobkibar.settings.infrastructure;

import bf.jobkibar.settings.domain.PlatformSettings;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformSettingsRepository extends JpaRepository<PlatformSettings, UUID> {
}

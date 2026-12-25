package com.joutio.screen.view;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Le dossier d'un compte : la suspension et le droit Premium en cours, s'il joue en Premium maintenant, son profil, les deux
 * historiques du plus ancien au plus récent et les signalements reçus, les plus récents d'abord.
 */
public record AdminUserDossier(AdminUser account, @Nullable UserSuspension currentSuspension, @Nullable UserPremium currentPremium,
                               boolean premium, @Nullable AdminProfileItem profile, List<UserSuspension> suspensions,
                               List<UserPremium> premiums, List<AdminUserReportItem> reports) {}

package org.primftpd.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import org.primftpd.R;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

/**
 * Simplified Tools hub consolidating secondary screens into large,
 * accessible Material 3 Expressive cards.
 */
public class ToolsFragment extends Fragment {

    private final Logger logger = LoggerFactory.getLogger(getClass());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.tools_hub, container, false);

        bindCard(view, R.id.cardToolClientActions, 0L, () ->
                openTool(new ClientActionFragment(), getString(R.string.clientActionsLabel)));
        bindCard(view, R.id.cardToolFingerprints, 40L, () ->
                openTool(new KeysFingerprintsFragment(), getString(R.string.iconKeysFingerprints)));
        bindCard(view, R.id.cardToolPubKeys, 80L, () ->
                openTool(new PubKeyAuthKeysFragment(), getString(R.string.pubkeyAuthKeysHeading)));
        bindCard(view, R.id.cardToolCleanSpace, 120L, () ->
                openTool(new CleanSpaceFragment(), getString(R.string.iconCleanSpace)));
        bindCard(view, R.id.cardToolPermissions, 160L, () ->
                startActivity(new android.content.Intent(requireContext(), OnboardingActivity.class)));
        bindCard(view, R.id.cardToolAbout, 200L, () ->
                openTool(new AboutFragment(), getString(R.string.iconAbout)));

        return view;
    }

    private void bindCard(View root, int id, long delayMs, Runnable action) {
        View card = root.findViewById(id);
        if (card == null) {
            return;
        }
        ExpressiveMotion.attachSpringTouch(card, 0.96f);
        ExpressiveMotion.springEnter(card, delayMs);
        card.setOnClickListener(v -> action.run());
    }

    private void openTool(Fragment fragment, String title) {
        logger.trace("openTool({})", title);
        if (getActivity() instanceof MainTabsActivity) {
            ((MainTabsActivity) getActivity()).openSecondaryFragment(fragment, title);
        }
    }
}

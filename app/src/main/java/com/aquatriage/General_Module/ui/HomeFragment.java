package com.aquatriage.General_Module.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.R;
import com.aquatriage.General_Module.model.User;
import com.aquatriage.General_Module.shell.AppModule;
import com.aquatriage.General_Module.shell.Navigator;

/** Home screen: greeting plus a card for every other module the user may open. */
public class HomeFragment extends Fragment {
    public HomeFragment() {
        super(R.layout.gm_fragment_home);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        User user = CoreApp.auth().getCurrentUser();
        if (user == null) {
            return;
        }

        ((TextView) view.findViewById(R.id.tv_greeting))
                .setText(getString(R.string.gm_hello_user, user.getFullName()));
        ((TextView) view.findViewById(R.id.tv_subtitle))
                .setText(user.isAdmin() ? R.string.gm_signed_in_admin : R.string.gm_signed_in_student);

        LinearLayout container = view.findViewById(R.id.modules_container);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (AppModule m : CoreApp.modules().visibleFor(user.getRole())) {
            if (m.id.equals(CoreApp.HOME_ID)) {
                continue;
            }
            View tile = inflater.inflate(R.layout.gm_item_module, container, false);
            ((TextView) tile.findViewById(R.id.tv_title)).setText(m.title);
            ((TextView) tile.findViewById(R.id.tv_description)).setText(m.description);
            ((ImageView) tile.findViewById(R.id.iv_icon)).setImageResource(m.iconRes);
            tile.setOnClickListener(v -> ((Navigator) requireActivity()).navigateTo(m.id));
            container.addView(tile);
        }
    }
}

package org.telegram.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;

public class UIAnimationsSettingsActivity extends BaseFragment {

    private RecyclerListView listView;
    private LinearLayoutManager layoutManager;
    private ListAdapter adapter;

    private int rowCount = 0;

    private int navSectionRow;
    private int capsuleAnimRow;
    private int capsuleAnimSection2Row;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public boolean onFragmentCreate() {
        navSectionRow = rowCount++;
        capsuleAnimRow = rowCount++;
        capsuleAnimSection2Row = rowCount++;
        return super.onFragmentCreate();
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(LocaleController.getString(R.string.HtsGramUIAnimations));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });
        if (parentLayout != null && parentLayout.isRightLayout()) {
            simpleActionBar.setBackButtonImage(R.drawable.ic_ab_close);
        }

        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;

        listView = new RecyclerListView(context);
        listView.setSections();
        listView.setItemAnimator(null);
        listView.setSectionsDrawBackground(true);
        listView.setLayoutAnimation(null);
        listView.setLayoutManager(layoutManager = new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false) {
            @Override
            public boolean supportsPredictiveItemAnimations() {
                return false;
            }
        });
        listView.setVerticalScrollBarEnabled(false);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        listView.setAdapter(adapter = new ListAdapter(context));
        listView.setOnItemClickListener((view, position, x, y) -> {
            if (position == capsuleAnimRow) {
                openCapsuleAnimDialog();
            }
        });

        return fragmentView;
    }

    private void openCapsuleAnimDialog() {
        if (getParentActivity() == null) {
            return;
        }
        final SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        final int selected = preferences.getInt(MainTabsLayout.CAPSULE_ANIM_PREF, MainTabsLayout.CAPSULE_ANIM_SPRING);
        Dialog dlg = AlertsCreator.createSingleChoiceDialog(getParentActivity(), new String[]{
                LocaleController.getString(R.string.HtsGramAnimCapsuleDefault),
                LocaleController.getString(R.string.HtsGramAnimCapsuleSlide)
        }, LocaleController.getString(R.string.HtsGramAnimCapsule), selected, (dialog, which) -> {
            preferences.edit().putInt(MainTabsLayout.CAPSULE_ANIM_PREF, which).commit();
            if (adapter != null) {
                adapter.notifyItemChanged(capsuleAnimRow);
            }
        });
        setVisibleDialog(dlg);
        dlg.show();
    }

    private static String getCapsuleAnimValue() {
        int mode = MessagesController.getGlobalMainSettings().getInt(MainTabsLayout.CAPSULE_ANIM_PREF, MainTabsLayout.CAPSULE_ANIM_SPRING);
        return LocaleController.getString(mode == MainTabsLayout.CAPSULE_ANIM_SLIDE ? R.string.HtsGramAnimCapsuleSlide : R.string.HtsGramAnimCapsuleDefault);
    }

    private static final int VIEW_TYPE_HEADER = 0;
    private static final int VIEW_TYPE_TEXT = 1;
    private static final int VIEW_TYPE_INFO = 2;

    private class ListAdapter extends RecyclerListView.SelectionAdapter {

        private final Context mContext;

        public ListAdapter(Context context) {
            mContext = context;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return holder.getAdapterPosition() == capsuleAnimRow;
        }

        @Override
        public int getItemCount() {
            return rowCount;
        }

        @Override
        public int getItemViewType(int position) {
            if (position == navSectionRow) {
                return VIEW_TYPE_HEADER;
            } else if (position == capsuleAnimRow) {
                return VIEW_TYPE_TEXT;
            }
            return VIEW_TYPE_INFO;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            if (viewType == VIEW_TYPE_HEADER) {
                view = new HeaderCell(mContext, resourceProvider);
            } else if (viewType == VIEW_TYPE_TEXT) {
                view = new TextSettingsCell(mContext, resourceProvider);
            } else {
                view = new TextInfoPrivacyCell(mContext, resourceProvider);
            }
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case VIEW_TYPE_HEADER: {
                    HeaderCell headerCell = (HeaderCell) holder.itemView;
                    headerCell.setText(LocaleController.getString(R.string.HtsGramAnimBottomNav));
                    break;
                }
                case VIEW_TYPE_TEXT: {
                    TextSettingsCell textCell = (TextSettingsCell) holder.itemView;
                    if (position == capsuleAnimRow) {
                        textCell.setTextAndValue(LocaleController.getString(R.string.HtsGramAnimCapsule), getCapsuleAnimValue(), false);
                    }
                    break;
                }
                case VIEW_TYPE_INFO: {
                    TextInfoPrivacyCell infoCell = (TextInfoPrivacyCell) holder.itemView;
                    infoCell.setText("");
                    infoCell.setBackground(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    break;
                }
            }
        }
    }
}

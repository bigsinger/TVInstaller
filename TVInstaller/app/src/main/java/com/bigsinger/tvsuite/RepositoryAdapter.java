package com.bigsinger.tvsuite;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.tvig.installer.data.RepositoryItem;

import java.util.List;

final class RepositoryAdapter extends BaseAdapter {
    private final List<RepositoryItem> items;
    private RepositoryItem selected;

    RepositoryAdapter(List<RepositoryItem> items) {
        this.items = items;
    }

    void setSelectedItem(RepositoryItem item) {
        selected = item;
        notifyDataSetChanged();
    }

    @Override public int getCount() { return items.size(); }
    @Override public RepositoryItem getItem(int index) { return items.get(index); }
    @Override public long getItemId(int index) { return index; }

    @Override public View getView(int position, View row, ViewGroup parent) {
        if (row == null) {
            row = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_repository, parent, false);
        }
        RepositoryItem item = items.get(position);
        boolean favorite = item.getSource() == RepositoryItem.Source.FAVORITE;
        boolean divider = favorite && (position == 0 || items.get(position - 1).getSource() != item.getSource());
        row.findViewById(R.id.sectionDivider).setVisibility(divider ? View.VISIBLE : View.GONE);
        row.findViewById(R.id.repoCard).setActivated(item.equals(selected));
        ((TextView) row.findViewById(R.id.repoName)).setText(item.getRepository());
        TextView description = row.findViewById(R.id.repoDescription);
        description.setText(item.getDescription());
        description.setVisibility(TextUtils.isEmpty(item.getDescription()) ? View.GONE : View.VISIBLE);
        TextView badge = row.findViewById(R.id.sourceBadge);
        badge.setText(favorite ? R.string.favorite_badge : R.string.preset_badge);
        badge.setTextColor(row.getResources().getColor(favorite ? R.color.gh_warning : R.color.gh_focus));
        row.setContentDescription(row.getResources().getString(R.string.repository_item_content_description,
                item.getRepository(), badge.getText()));
        return row;
    }
}

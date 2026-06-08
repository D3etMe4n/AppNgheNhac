package org.example.util;

import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Menu;
import javafx.scene.control.SeparatorMenuItem;
import org.example.api.SubsonicClient;
import org.example.api.model.Song;
import org.example.api.model.Album;
import org.example.player.PlayerService;
import javafx.application.Platform;
import java.util.List;

public class ContextMenuHelper {

    public static ContextMenu createSongMenu(Song song, SubsonicClient client) {
        ContextMenu menu = new ContextMenu();
        menu.getStyleClass().add("custom-context-menu");
        
        MenuItem playNext = new MenuItem("Phát tiếp theo");
        MenuItem addToQueue = new MenuItem("Thêm vào danh sách chờ");
        MenuItem toggleLike = new MenuItem(song.isStarred() ? "Bỏ yêu thích" : "Yêu thích");
        Menu addToPlaylistMenu = new Menu("Thêm vào Playlist");

        playNext.setOnAction(e -> PlayerService.getInstance().addNext(song, client));
        addToQueue.setOnAction(e -> PlayerService.getInstance().addToQueue(song, client));

        // Fetch playlists dynamically when the menu is shown
        menu.setOnShowing(e -> {
            if (addToPlaylistMenu.getItems().isEmpty()) {
                MenuItem loading = new MenuItem("Đang tải...");
                addToPlaylistMenu.getItems().add(loading);
                AsyncTask.run(
                    () -> client.getPlaylists().join(),
                    playlists -> {
                        addToPlaylistMenu.getItems().clear();
                        for (org.example.api.model.Playlist p : playlists) {
                            MenuItem pItem = new MenuItem(p.name);
                            pItem.setOnAction(ev -> client.addToPlaylist(p.id, song.id));
                            addToPlaylistMenu.getItems().add(pItem);
                        }
                    },
                    err -> addToPlaylistMenu.getItems().clear()
                );
            }
        });

        toggleLike.setOnAction(e -> {
            boolean currentlyStarred = song.isStarred();
            AsyncTask.run(
                () -> {
                    if (currentlyStarred) client.unstar(song.id).join();
                    else client.star(song.id).join();
                    return null;
                },
                (v) -> {
                    song.starred = currentlyStarred ? null : "now";
                    // It would require refreshing UI but it updates the object for now
                },
                err -> System.err.println("Could not toggle star: " + err.getMessage())
            );
        });

        menu.getItems().addAll(playNext, addToQueue, addToPlaylistMenu, new SeparatorMenuItem(), toggleLike);
        return menu;
    }

    public static ContextMenu createAlbumMenu(Album album, SubsonicClient client) {
        ContextMenu menu = new ContextMenu();
        menu.getStyleClass().add("custom-context-menu");
        
        MenuItem playNext = new MenuItem("Phát Album tiếp theo");
        MenuItem addToQueue = new MenuItem("Thêm Album vào danh sách chờ");
        MenuItem toggleLike = new MenuItem(album.isStarred() ? "Bỏ yêu thích" : "Yêu thích");
        
        playNext.setOnAction(e -> {
            AsyncTask.run(
                () -> client.getAlbumSongs(album.id).join(),
                songs -> {
                    if (!songs.isEmpty()) PlayerService.getInstance().addNext(songs, client);
                },
                err -> System.err.println("Load album songs failed: " + err.getMessage())
            );
        });
        
        addToQueue.setOnAction(e -> {
            AsyncTask.run(
                () -> client.getAlbumSongs(album.id).join(),
                songs -> {
                    if (!songs.isEmpty()) PlayerService.getInstance().addToQueue(songs, client);
                },
                err -> System.err.println("Load album songs failed: " + err.getMessage())
            );
        });
        
        toggleLike.setOnAction(e -> {
            boolean currentlyStarred = album.isStarred();
            AsyncTask.run(
                () -> {
                    if (currentlyStarred) client.unstar("albumId", album.id).join();
                    else client.star("albumId", album.id).join();
                    return null;
                },
                (v) -> {
                    album.starred = currentlyStarred ? null : "now";
                },
                err -> System.err.println("Could not toggle star: " + err.getMessage())
            );
        });

        menu.getItems().addAll(playNext, addToQueue, new SeparatorMenuItem(), toggleLike);
        return menu;
    }
}

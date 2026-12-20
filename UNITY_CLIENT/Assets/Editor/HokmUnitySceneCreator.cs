#if UNITY_EDITOR
using UnityEditor;
using UnityEditor.SceneManagement;
using UnityEngine;

/// <summary>Creates a scene with the 3D blockout and fully wired offline UGUI match.</summary>
public static class HokmUnitySceneCreator
{
    [MenuItem("Hokm Irani/Create Playable Offline Scene")]
    public static void CreatePlayableOfflineScene()
    {
        const string folder = "Assets/Scenes";
        if (!AssetDatabase.IsValidFolder(folder))
            AssetDatabase.CreateFolder("Assets", "Scenes");

        EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);
        GameObject root = new GameObject("HokmPlayableScene");
        root.AddComponent<HokmUnitySceneBootstrap>();
        root.AddComponent<HokmPlayableMatchController>();
        Selection.activeGameObject = root;

        const string scenePath = "Assets/Scenes/HokmPlayableOffline.unity";
        EditorSceneManager.SaveScene(UnityEngine.SceneManagement.SceneManager.GetActiveScene(), scenePath);
        EditorBuildSettings.scenes = new[] { new EditorBuildSettingsScene(scenePath, true) };
        AssetDatabase.SaveAssets();
        Debug.Log("Hokm Irani playable offline scene created: " + scenePath);
    }

    [MenuItem("Hokm Irani/Create Starter 3D Scene")]
    public static void CreateStarterScene()
    {
        CreatePlayableOfflineScene();
    }
}
#endif

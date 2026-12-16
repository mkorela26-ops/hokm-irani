#if UNITY_EDITOR
using System.IO;
using UnityEditor;
using UnityEditor.SceneManagement;
using UnityEngine;

/// <summary>Creates a starter Unity scene containing the runtime Hokm presentation bootstrap.</summary>
public static class HokmUnitySceneCreator
{
    [MenuItem("Hokm Irani/Create Starter 3D Scene")]
    public static void CreateStarterScene()
    {
        const string folder = "Assets/Scenes";
        if (!AssetDatabase.IsValidFolder(folder))
            AssetDatabase.CreateFolder("Assets", "Scenes");

        EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);
        var root = new GameObject("HokmSceneBootstrap");
        root.AddComponent<HokmUnitySceneBootstrap>();
        Selection.activeGameObject = root;

        const string scenePath = "Assets/Scenes/HokmIranStarter.unity";
        EditorSceneManager.SaveScene(UnityEngine.SceneManagement.SceneManager.GetActiveScene(), scenePath);
        AssetDatabase.SaveAssets();
        Debug.Log("Hokm Irani starter scene created: " + scenePath);
    }
}
#endif

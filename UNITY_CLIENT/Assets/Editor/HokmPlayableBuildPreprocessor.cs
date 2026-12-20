#if UNITY_EDITOR
using System.Collections.Generic;
using System.Linq;
using UnityEditor;
using UnityEditor.Build;
using UnityEditor.Build.Reporting;
using UnityEditor.SceneManagement;
using UnityEngine;
using UnityEngine.SceneManagement;

/// <summary>
/// Ensures a generated playable offline scene exists and is included in player builds.
/// Applies the agreed Android prototype settings without requiring a manually saved scene.
/// </summary>
public sealed class HokmPlayableBuildPreprocessor : IPreprocessBuildWithReport
{
    public int callbackOrder => -1000;

    public void OnPreprocessBuild(BuildReport report)
    {
        EnsurePlayableScene();
        if (report.summary.platform == BuildTarget.Android)
        {
            PlayerSettings.SetApplicationIdentifier(BuildTargetGroup.Android, "com.hokmstudio.hokmirani");
            PlayerSettings.Android.targetArchitectures = AndroidArchitecture.ARM64;
            PlayerSettings.Android.minSdkVersion = Android最低SdkVersion();
            PlayerSettings.SetScriptingBackend(BuildTargetGroup.Android, ScriptingImplementation.IL2CPP);
        }
    }

    private static Android最低SdkVersion Android最低SdkVersion()
    {
        return Android最低SdkVersion.AndroidApiLevel24;
    }

    private static void EnsurePlayableScene()
    {
        const string scenePath = "Assets/Scenes/HokmPlayableOffline.unity";
        if (!AssetDatabase.IsValidFolder("Assets/Scenes"))
            AssetDatabase.CreateFolder("Assets", "Scenes");

        if (!System.IO.File.Exists(scenePath))
        {
            Scene scene = EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);
            GameObject root = new GameObject("HokmPlayableScene");
            root.AddComponent<HokmUnitySceneBootstrap>();
            root.AddComponent<HokmPlayableMatchController>();
            EditorSceneManager.SaveScene(scene, scenePath);
        }

        List<EditorBuildSettingsScene> scenes = EditorBuildSettings.scenes.ToList();
        if (!scenes.Any(s => s.path == scenePath))
            scenes.Add(new EditorBuildSettingsScene(scenePath, true));
        EditorBuildSettings.scenes = scenes.ToArray();
        AssetDatabase.SaveAssets();
    }
}
#endif
